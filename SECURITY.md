# Security policy

## Supported versions

Security fixes are made on the latest release.

## Reporting a vulnerability

Please do not open a public issue. Report it privately through GitHub instead: on the repository's **Security** tab, choose **Report a vulnerability**.

Dachs passes entity data to your listeners. If you log or audit it, check which fields it contains: by default, static, `transient`, `@Transient` and `@EntityListenerIgnore` fields are left out of events. Use `@EntityListenerIgnore` for persistent fields that hold secrets.
