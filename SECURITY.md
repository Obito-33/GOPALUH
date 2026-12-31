# Security

The documented backend command binds to `127.0.0.1`. CORS allows only the local Vite origins. Do not change the bind address to a public interface: authentication and paired-device transport security are not implemented. The API is intended for local development only.

Memory rejects obvious credential-like content and supports deletion. This is a basic safeguard, not a secret detector. Do not enter passwords or tokens. Workspace path resolution rejects paths outside its configured root and file creation refuses overwrites; the current API does not expose file operations. There is no shell execution, administrator access, background microphone, or network upload feature.
