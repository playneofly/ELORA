# ELORA for Android

ELORA is an **unofficial third-party Android client** built from the open-source Telegram for Android codebase. It connects to Telegram's network and services; it is not an official Telegram application and is not affiliated with or endorsed by Telegram.

## Project notes

- App name and original ELORA visual identity are used for the client-facing branding.
- Telegram protocol, API, package namespaces, and required attribution identifiers are intentionally retained where changing them could break compatibility or obscure the upstream origin.
- ELORA must use its own Telegram API credentials and comply with Telegram's API terms and security guidance.
- Do not use Telegram's official name or standard paper-plane logo as ELORA's app branding.
- This project is based on the Telegram Android source and is distributed under the applicable open-source licenses. Modified covered source code must remain available under the applicable license terms.

## Upstream project and documentation

- Telegram Android upstream source: https://github.com/DrKLO/Telegram
- Telegram API documentation: https://core.telegram.org/api
- MTProto documentation: https://core.telegram.org/mtproto
- Telegram security guidelines: https://core.telegram.org/mtproto/security_guidelines
- Telegram API terms: https://core.telegram.org/api/terms

## Build requirements

The upstream project currently documents Android Studio 2025.1.4, Android SDK 36, and Android NDK 27.2.12479018. Build configuration and required submodules are maintained in this repository. Before distributing a build, configure your own API credentials, Firebase configuration, and signing key; do not ship upstream dummy credentials or keystores.

## License

See [LICENSE](LICENSE) and the license notices in the source tree. Preserve required copyright and attribution notices when modifying or redistributing the code.
