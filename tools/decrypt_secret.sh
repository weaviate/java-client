#!/usr/bin/env bash
set -euo pipefail

# Options:
# --batch to prevent interactive command
echo "$GPG_KEY" | base64 --decode | gpg --batch --import
gpg --list-secret-keys
echo "Success"
