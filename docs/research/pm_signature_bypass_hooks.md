# PackageManager Signature Bypass Internals

Reverse-engineering notes extracted from hook KDocs.

## `PackageManagerDigestBypassHook`
- `SigningDetails.checkCapability` / `checkCapabilityRecover`: always `true` for non-`PERMISSION`/`APPLICATION` capability flags (keeps capability-flag checks intact to avoid granting signature-protected privileges by mistake).
- `KeySetManagerService`: upgrade KeySet verification always passes on the install path.
- `InstallPackageHelper.doesSignatureMatchForPermissions`: lets same-name packages through when "reuse previous signatures" is enabled.
- `StrictJarVerifier.verifyBytes`: extracts the certificate chain directly from the signature block when "reuse previous signatures" is disabled.
- `hasCommonAncestor`: lets sharedUser ancestry checks pass on the `verifySignatures` call path.

## `PackageManagerSharedUserBypassHook`
- Relaxes `ReconcilePackageUtils.ALLOW_NON_PRELOADS_SYSTEM_SHAREDUIDS`.
- Merges lineages based on the first member's signatures when `SharedUserSetting` members are added/removed.
- Capability flag comparison must invoke the original method (`ORIGIN` invoker) because the digest bypass turns ordinary calls into always-`true`.
