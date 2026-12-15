#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")"
umask 077
if [[ ! -s site/demo.pem ]]; then
  openssl genpkey -algorithm EC -pkeyopt ec_paramgen_curve:P-256 -out site/demo.pem
fi
openssl pkey -in site/demo.pem -pubout -out site/local-demo.pem
