# Original-based Forma integration

The base is Ben's exact Drive transfer, SHA-256 a4f6168e018e4237a51bbb8f3ee690dc161fb2dfca3ba83d4f98c5231a2f0eba. The committed immutable copy is the same file. The Gradle project's separate APK is not a replacement baseline.

The integration build adds only a Kotlin DEX and the optional **Forma Next** icon to a rebuilt test copy. It does not register a second Home handler, change original manifest permissions or components, or overwrite original.apk. Automated gates require byte-for-byte preservation of all eleven original DEX files and native/asset entries, matching resource name-to-ID mappings, and an identical decoded manifest except for the new entry. That still does not prove original runtime feature parity. The original code is compiled, not editable Kotlin source.

CI installs the signed candidate on a fresh emulator, verifies that the original Home still owns HOME, then launches both original Home and Forma Next. The test APK is archived only after these checks. It uses an integration test signer, not the original certificate: it cannot upgrade the installed original in place. Do not uninstall the original from a real device to try this build. Physical and per-feature tests and stable signing remain in the production release gate.
