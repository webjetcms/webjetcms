#!/bin/bash

set -e
cd "${1:-$(dirname "$0")/tomcat/conf}"
umask 077

# Generate a self-signed certificate for local HTTPS.
openssl req -new -newkey rsa:2048 -nodes -subj '/CN=localhost' \
    -keyout localhost-rsa-key.pem -out localhost-rsa-csr.pem
openssl x509 -req -days 365 -in localhost-rsa-csr.pem \
    -signkey localhost-rsa-key.pem -out localhost-rsa-cert.pem \
    -extfile <(printf '%s\n' 'subjectAltName=DNS:localhost,IP:127.0.0.1')
