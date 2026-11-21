# Platform signing

`platform.pk8` / `platform.x509.pem` are the **public AOSP test platform key**
from `build/make/target/product/security/` (mirrored at
`aosp-mirror/platform_build`). They are not secret.

`platform.p12` is a PKCS#12 keystore generated from them:

```sh
openssl pkcs8 -inform DER -nocrypt -in platform.pk8 -out platform.key.pem
openssl pkcs12 -export -in platform.x509.pem -inkey platform.key.pem \
    -name platform -out platform.p12 -password pass:android
```

Gradle uses it for the `release` build:

- store type: `PKCS12`
- store/key password: `android`
- alias: `platform`

## What this actually gets you

The APK is signed with the AOSP *test* platform certificate
(`CN=Android`, SHA-256 `C8:A2:E9:BC:CF:59:7C:2F:B6:DC:66:BE:E2:93:FC:13:F2:FC:47:EC:77:BC:6B:2B:0D:52:C1:1F:51:19:2A:B8`).

It only counts as the platform signature on devices whose system image is
signed with the same test key — emulators, AOSP builds, and userdebug/eng
ROMs. Retail devices (Pixel, Samsung, etc.) use OEM-specific platform keys,
so `signature`-level permissions will **not** be granted there.

