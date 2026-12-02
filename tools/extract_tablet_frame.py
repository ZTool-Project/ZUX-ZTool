#!/usr/bin/env python3
"""Reference implementation for extracting the tablet bezel overlay from aligned
ZUI "About Device" header PNGs.

This script is an executable specification for the downstream implementation of
TODOS.md ("支持自动给设置自定义头图加平板边框"), NOT a batch converter.

Given N >= 2 aligned stock header images that share the exact same device frame
but differ in screen wallpaper, the algorithm recovers a transparent-cutout RGBA
bezel overlay and its viewport geometry in four stages:

1. **Multi-image RGB spread**: Compute the per-pixel max RGB range across all
   inputs. Pixels belonging to the static outer bezel have ``spread == 0``.
   (A naive global ``spread == 0`` mask cannot be used directly because static
   interior UI elements—such as status bar or lockscreen camera icons—also
   happen to coincide in color across wallpapers.)
2. **Median inward geometry & bezel color detection**: Locate the outer non-zero
   alpha bounding box, then scan inward across the central 50% of rows/columns
   until ``spread > 0`` to find the exact rectangular screen viewport bounds and
   sample the inner bezel RGB color ``F``.
3. **Screen interior cutout**: Copy one source image and zero out the entire
   detected screen rectangle, cleanly eliminating all wallpapers and static
   interior icons.
4. **BFS-connected inner corner alpha matting**: For each of the four rounded
   inner corners, pick the input image whose local patch just inside the arc is
   most uniform (lowest spatial std) with sufficient contrast against ``F``. Run
   a 4-connected BFS from the corner apex inside a ``K x K`` window (where
   ``K`` is the max bezel thickness) and invert Porter-Duff ``SrcOver``
   (``C = alpha * F + (1 - alpha) * B``) with a collinearity check so only true
   anti-aliased bezel corner pixels are restored.

Usage:
    python tools/extract_tablet_frame.py img1.png img2.png [...] [-o OUTPUT] [--dry-run]
"""

from __future__ import annotations

import argparse
from collections import deque
from dataclasses import dataclass
from pathlib import Path

import numpy as np
from PIL import Image

REPO_ROOT = Path(__file__).resolve().parent.parent
DEFAULT_OUTPUT = (
    REPO_ROOT / "app" / "src" / "main" / "res" / "drawable-nodpi" / "about_device_tablet_frame.png"
)


@dataclass(frozen=True)
class FrameGeometry:
    """Detected canvas, bezel outer bounds, inner viewport bounds, and bezel color."""

    canvas_width: int
    canvas_height: int
    outer_box: tuple[int, int, int, int]  # (x0, y0, x1, y1) inclusive
    inner_box: tuple[int, int, int, int]  # (x0, y0, x1, y1) inclusive
    bezel_rgb: tuple[int, int, int]

    @property
    def outer_size(self) -> tuple[int, int]:
        x0, y0, x1, y1 = self.outer_box
        return (x1 - x0 + 1, y1 - y0 + 1)

    @property
    def inner_size(self) -> tuple[int, int]:
        x0, y0, x1, y1 = self.inner_box
        return (x1 - x0 + 1, y1 - y0 + 1)

    @property
    def bezel_thickness(self) -> tuple[int, int, int, int]:
        """Return (left, top, right, bottom) bezel thickness in pixels."""
        ox0, oy0, ox1, oy1 = self.outer_box
        ix0, iy0, ix1, iy1 = self.inner_box
        return (ix0 - ox0, iy0 - oy0, ox1 - ix1, oy1 - iy1)


def load_aligned_headers(paths: list[Path]) -> list[np.ndarray]:
    """Load >= 2 aligned RGBA PNGs and verify matching dimensions and outer alpha."""
    if len(paths) < 2:
        raise ValueError(f"At least 2 aligned header images are required, got {len(paths)}")

    images = [np.array(Image.open(p).convert("RGBA"), dtype=np.uint8) for p in paths]
    ref_shape = images[0].shape
    ref_alpha = images[0][:, :, 3]

    for path, arr in zip(paths[1:], images[1:]):
        if arr.shape != ref_shape:
            raise ValueError(f"Dimension mismatch for {path}: {arr.shape} != {ref_shape}")
        if not np.array_equal(arr[:, :, 3], ref_alpha):
            raise ValueError(f"Alpha channel mismatch for {path}")

    return images


def compute_rgb_spread(images: list[np.ndarray]) -> np.ndarray:
    """Compute per-pixel max channel range across all aligned images."""
    stack = np.stack([img[:, :, :3].astype(np.int16) for img in images], axis=0)
    return np.max(np.max(stack, axis=0) - np.min(stack, axis=0), axis=2)


def detect_frame_geometry(images: list[np.ndarray], rgb_spread: np.ndarray) -> FrameGeometry:
    """Detect outer bezel bounds, inner screen cutout bounds, and bezel RGB color."""
    height, width = images[0].shape[:2]
    alpha = images[0][:, :, 3]
    ys, xs = np.where(alpha > 0)
    if len(xs) == 0:
        raise ValueError("Input images have an empty alpha channel")

    ox0, oy0, ox1, oy1 = int(xs.min()), int(ys.min()), int(xs.max()), int(ys.max())

    # Scan inward across the central 50% of rows/columns so corner rounding and
    # occasional coincident wallpaper pixels cannot skew the screen boundary.
    mid_ys = range(oy0 + (oy1 - oy0) // 4, oy1 - (oy1 - oy0) // 4)
    mid_xs = range(ox0 + (ox1 - ox0) // 4, ox1 - (ox1 - ox0) // 4)

    ix0 = int(np.median([next(x for x in range(ox0, ox1 + 1) if rgb_spread[y, x] > 0) for y in mid_ys]))
    ix1 = int(np.median([next(x for x in range(ox1, ox0 - 1, -1) if rgb_spread[y, x] > 0) for y in mid_ys]))
    iy0 = int(np.median([next(y for y in range(oy0, oy1 + 1) if rgb_spread[y, x] > 0) for x in mid_xs]))
    iy1 = int(np.median([next(y for y in range(oy1, oy0 - 1, -1) if rgb_spread[y, x] > 0) for x in mid_xs]))

    outer_mask = np.ones((height, width), dtype=bool)
    outer_mask[iy0 : iy1 + 1, ix0 : ix1 + 1] = False
    if np.any(rgb_spread[outer_mask] > 0):
        raise ValueError("Pixels outside detected inner viewport differ across inputs; inputs may not be aligned")

    # Sample straight inner bezel edges right outside the viewport cutout.
    edge_samples = np.concatenate(
        [
            images[0][iy0 - 1, list(mid_xs), :3],
            images[0][iy1 + 1, list(mid_xs), :3],
            images[0][list(mid_ys), ix0 - 1, :3],
            images[0][list(mid_ys), ix1 + 1, :3],
        ],
        axis=0,
    )
    bezel_rgb = tuple(int(v) for v in np.median(edge_samples, axis=0))

    return FrameGeometry(
        canvas_width=width,
        canvas_height=height,
        outer_box=(ox0, oy0, ox1, oy1),
        inner_box=(ix0, iy0, ix1, iy1),
        bezel_rgb=bezel_rgb,
    )


def _select_corner_reference(
    images: list[np.ndarray],
    bezel_vec: np.ndarray,
    cy: int,
    dy: int,
    cx: int,
    dx: int,
) -> tuple[int, np.ndarray]:
    """Choose the input image with the smoothest local background near a corner."""
    height, width = images[0].shape[:2]
    ry = int(np.clip(cy + dy * 4, 1, height - 2))
    rx = int(np.clip(cx + dx * 4, 1, width - 2))
    ys_p = [ry - 1, ry, ry + 1]
    xs_p = [rx - 1, rx, rx + 1]

    best_idx = -1
    best_std = float("inf")
    best_bg = np.zeros(3, dtype=np.float64)

    for idx, img in enumerate(images):
        patch = img[np.ix_(ys_p, xs_p, [0, 1, 2])].astype(np.float64)
        spatial_std = float(np.mean(np.std(patch, axis=(0, 1))))
        bg = np.median(patch.reshape(-1, 3), axis=0)
        contrast = float(np.max(np.abs(bg - bezel_vec)))
        if contrast > 30.0 and spatial_std < best_std:
            best_std = spatial_std
            best_idx = idx
            best_bg = bg

    if best_idx < 0:
        raise ValueError(f"No input image provides sufficient contrast at corner ({cx}, {cy})")

    return best_idx, best_bg


def recover_inner_corners(
    images: list[np.ndarray],
    rgb_spread: np.ndarray,
    geom: FrameGeometry,
    out: np.ndarray,
) -> None:
    """Restore solid and anti-aliased rounded inner corner bezel pixels via BFS matting."""
    ix0, iy0, ix1, iy1 = geom.inner_box
    bezel_u8 = np.array(geom.bezel_rgb, dtype=np.uint8)
    bezel_vec = bezel_u8.astype(np.float64)
    search_window = max(geom.bezel_thickness)

    corners = [
        (iy0, +1, ix0, +1),  # top-left
        (iy0, +1, ix1, -1),  # top-right
        (iy1, -1, ix0, +1),  # bottom-left
        (iy1, -1, ix1, -1),  # bottom-right
    ]

    for cy, dy, cx, dx in corners:
        ref_idx, bg = _select_corner_reference(images, bezel_vec, cy, dy, cx, dx)
        valid_channels = np.abs(bg - bezel_vec) > 20.0
        ref_img = images[ref_idx]

        # Flood-fill from the corner apex (0, 0) and expand only through accepted bezel
        # pixels so interior gradients or icons cannot be misclassified as corner AA.
        visited = {(0, 0)}
        queue: deque[tuple[int, int]] = deque([(0, 0)])

        while queue:
            oy, ox = queue.popleft()
            y = cy + dy * oy
            x = cx + dx * ox

            if rgb_spread[y, x] == 0:
                alpha_u8 = 255
            else:
                color = ref_img[y, x, :3].astype(np.float64)
                alpha_est = float(
                    np.clip(
                        1.0 - np.mean((color[valid_channels] - bezel_vec[valid_channels]) / (bg[valid_channels] - bezel_vec[valid_channels])),
                        0.0,
                        1.0,
                    )
                )
                reconstructed = alpha_est * bezel_vec + (1.0 - alpha_est) * bg
                if alpha_est >= 0.02 and np.max(np.abs(color - reconstructed)) <= 4.0:
                    alpha_u8 = int(round(alpha_est * 255.0))
                else:
                    alpha_u8 = 0

            if alpha_u8 > 0:
                out[y, x, :3] = bezel_u8
                out[y, x, 3] = alpha_u8
                for ny, nx in ((oy + 1, ox), (oy - 1, ox), (oy, ox + 1), (oy, ox - 1)):
                    if 0 <= ny < search_window and 0 <= nx < search_window and (ny, nx) not in visited:
                        visited.add((ny, nx))
                        queue.append((ny, nx))


def extract_tablet_frame(images: list[np.ndarray]) -> tuple[np.ndarray, FrameGeometry]:
    """Extract an RGBA tablet bezel overlay and its viewport geometry."""
    rgb_spread = compute_rgb_spread(images)
    geom = detect_frame_geometry(images, rgb_spread)

    out = images[0].copy()
    ix0, iy0, ix1, iy1 = geom.inner_box
    out[iy0 : iy1 + 1, ix0 : ix1 + 1] = 0

    recover_inner_corners(images, rgb_spread, geom, out)
    return out, geom


def parse_args() -> argparse.Namespace:
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument(
        "sources",
        nargs="+",
        type=Path,
        help="two or more aligned stock header PNG files differing in screen wallpaper",
    )
    parser.add_argument(
        "-o",
        "--output",
        type=Path,
        default=DEFAULT_OUTPUT,
        help=f"output RGBA PNG path (default: {DEFAULT_OUTPUT})",
    )
    parser.add_argument(
        "--dry-run",
        action="store_true",
        help="detect and print frame geometry without writing an output PNG",
    )
    return parser.parse_args()


def main() -> None:
    args = parse_args()
    for path in args.sources:
        if not path.is_file():
            raise SystemExit(f"Source image not found: {path}")

    images = load_aligned_headers(args.sources)
    frame_rgba, geom = extract_tablet_frame(images)

    ix0, iy0, ix1, iy1 = geom.inner_box
    iw, ih = geom.inner_size
    ow, oh = geom.outer_size
    print(f"Canvas size     : {geom.canvas_width}x{geom.canvas_height}")
    print(f"Outer bezel box : x=[{geom.outer_box[0]}, {geom.outer_box[2]}], y=[{geom.outer_box[1]}, {geom.outer_box[3]}] ({ow}x{oh})")
    print(f"Inner screen box: x=[{ix0}, {ix1}], y=[{iy0}, {iy1}] ({iw}x{ih})")
    print(f"Bezel thickness : left={geom.bezel_thickness[0]}, top={geom.bezel_thickness[1]}, right={geom.bezel_thickness[2]}, bottom={geom.bezel_thickness[3]}")
    print(f"Bezel RGB color : {geom.bezel_rgb}")

    if not args.dry_run:
        args.output.parent.mkdir(parents=True, exist_ok=True)
        Image.fromarray(frame_rgba, mode="RGBA").save(args.output, format="PNG", optimize=True)
        print(f"Wrote {args.output} ({args.output.stat().st_size} bytes)")


if __name__ == "__main__":
    main()
