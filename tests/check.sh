#!/bin/bash
set -eu
cd "$(dirname "$0")/.."
bash demo.sh
node site/test.mjs
PHP=$(command -v php) node site/flow-test.mjs
php -l wordpress/plainage/plainage.php
php -l wordpress/plainage/verify.php
classes=$(mktemp -d)
trap 'rm -rf "$classes"' EXIT
javac -d "$classes" Document.java tests/DocumentTest.java
java -ea -cp "$classes" uk.co.plainage.preview.DocumentTest
