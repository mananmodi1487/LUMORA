# Security Policy — LUMORA CAMERA

## Supported Versions

| Version | Supported |
| --- | --- |
| `0.1.x` / `main` | Yes |

## Reporting a Vulnerability

If you discover a security issue (for example, JNI memory safety bugs in `lumora_engine`, unsafe file/URI parsing in `.onnx` import, intent exposure, or accidental secret leakage):

1. **Do not** open a public GitHub issue with exploit details or sensitive payloads.
2. Report privately via GitHub Security Advisories (`Security` -> `Advisories` -> `Report a vulnerability` on `https://github.com/mananmodi1487/LUMORA`) or email the maintainer (`mananmodi148@gmail.com`).
3. Include affected version/commit, reproduction steps, and impact assessment.

## Security & Supply-Chain Guarantees
- **Offline by design:** No `INTERNET` permission in `AndroidManifest.xml`.
- **Release signing integrity:** Official APKs are signed strictly inside GitHub Actions using encrypted repository secrets and published with `SHA256SUMS.txt`. Never install APKs from untrusted mirrors without verifying the SHA-256 checksum and signing certificate.
- **No secrets in git:** Keystores (`*.jks`, `*.keystore`), passwords, and `.env` files are excluded via `.gitignore`.
- **Bounded memory & JNI safety:** Image buffers in `lumora_engine` and `OnnxSuperResInference` validate dimensions, tensor shapes, data types, and normalization ranges before allocation.
