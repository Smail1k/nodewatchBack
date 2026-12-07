#!/usr/bin/env python3
"""Создаёт отдельный локальный TLS-набор, не перезаписывая существующие файлы."""
import hashlib
import os
from pathlib import Path
import secrets
import subprocess
import sys

if len(sys.argv) != 2:
    raise SystemExit('Usage: python3 scripts/create-dev-tls.py /absolute/private/directory')
folder = Path(sys.argv[1])
if not folder.is_absolute():
    raise SystemExit('An absolute directory is required')
folder.mkdir(mode=0o700, parents=True, exist_ok=False)
password = secrets.token_urlsafe(32)
password_file = folder / 'store-password'
with password_file.open('x') as output:
    os.chmod(password_file, 0o600)
    output.write(password)
environment = dict(os.environ, NODEWATCH_TLS_PASSWORD=password)
subprocess.run(['keytool', '-genkeypair', '-alias', 'nodewatch-dev', '-keyalg', 'RSA', '-keysize', '3072',
                '-validity', '30', '-dname', 'CN=localhost', '-ext', 'SAN=dns:localhost,ip:127.0.0.1',
                '-storetype', 'PKCS12', '-keystore', str(folder / 'server.p12'),
                '-storepass:env', 'NODEWATCH_TLS_PASSWORD'], env=environment, check=True)
os.chmod(folder / 'server.p12', 0o600)
subprocess.run(['keytool', '-exportcert', '-rfc', '-alias', 'nodewatch-dev',
                '-keystore', str(folder / 'server.p12'), '-storepass:env', 'NODEWATCH_TLS_PASSWORD',
                '-file', str(folder / 'server.crt')], env=environment, check=True)
# Отпечаток вычисляется по DER сертификата, а не по тексту PEM.
import ssl
certificate = ssl.PEM_cert_to_DER_cert((folder / 'server.crt').read_text())
print('Public certificate:', folder / 'server.crt')
print('SHA-256 fingerprint:', hashlib.sha256(certificate).hexdigest())
print('Password stored in a private file; no secret values were printed.')
