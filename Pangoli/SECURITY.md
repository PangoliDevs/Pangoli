# Pangoli Security Policy

## Built-in Protections
- **LAN Remote Control Auth**: Constant-time PIN verification (`hmac.compare_digest` / `MessageDigest.isEqual`) prevents timing attacks.
- **Brute-Force Rate Limiting**: Repeated invalid PIN attempts trigger automatic temporary lockouts (HTTP `429`).
- **Command Injection Protection**: Windows app launching avoids unescaped shell command concatenation and caps incoming payload sizes.
- **Transport Security**: External AI requests use HTTPS. Android `network_security_config.xml` restricts cleartext HTTP traffic strictly to local network (RFC 1918) LAN pairing.
- **Backup Protection**: Android `android:allowBackup="false"` prevents API keys and remote PINs from being copied to unencrypted cloud backups.
- **GitHub Skills Safety**: Skills/repositories are never installed silently. Pangoli searches GitHub, asks for explicit confirmation, and accepts only `https://github.com/` URLs.

## Reporting Vulnerabilities
If you discover a security issue, please avoid posting live keys or exploits publicly and report it privately to the maintainer.
