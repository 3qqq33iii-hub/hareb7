#!/usr/bin/env python3
"""Fail CI if Matjar Harib's Android release identity/signing invariants drift."""
from pathlib import Path
import json
import re
import sys

gradle_path = Path("app/build.gradle.kts")
if not gradle_path.is_file():
    sys.exit("FAIL: app/build.gradle.kts is missing")
source = gradle_path.read_text(encoding="utf-8")

def require(pattern: str, description: str) -> None:
    if not re.search(pattern, source, re.MULTILINE | re.DOTALL):
        sys.exit(f"FAIL: protected release invariant missing or changed: {description}")

require(r'namespace\s*=\s*"com\.example"', 'namespace must remain com.example')
require(r'applicationId\s*=\s*"com\.matjarharib\.xkrpzm"', 'applicationId must remain com.matjarharib.xkrpzm')
require(r'create\("release"\)\s*\{(?:(?!\n\s*\}).)*?keyAlias\s*=\s*"upload"', 'release signing config and upload alias')
require(r'val\s+keystorePath\s*=\s*System\.getenv\("KEYSTORE_PATH"\)\s*\?:\s*"\$\{rootDir\}/my-upload-key\.jks"', 'official upload keystore path resolution')
require(r'storePassword\s*=\s*System\.getenv\("STORE_PASSWORD"\)', 'store password must come from environment')
require(r'keyPassword\s*=\s*System\.getenv\("KEY_PASSWORD"\)', 'key password must come from environment')
require(r'release\s*\{(?:(?!\n\s*\}).)*?signingConfig\s*=\s*signingConfigs\.getByName\("release"\)', 'release build must use release signing config')
require(r'debug\s*\{(?:(?!\n\s*\}).)*?signingConfig\s*=\s*signingConfigs\.getByName\("debugConfig"\)', 'debug build must remain separately debug-signed')

# Firebase project/app identity is part of the production login and OAuth identity.
firebase_path = Path("app/google-services.json")
if not firebase_path.is_file():
    sys.exit("FAIL: app/google-services.json is missing")
try:
    firebase = json.loads(firebase_path.read_text(encoding="utf-8"))
    project_id = firebase["project_info"]["project_id"]
    clients = firebase["client"]
    package_names = {
        client["client_info"]["android_client_info"]["package_name"]
        for client in clients
        if "android_client_info" in client.get("client_info", {})
    }
except (KeyError, TypeError, json.JSONDecodeError) as exc:
    sys.exit(f"FAIL: Firebase Android configuration is invalid: {exc}")
if project_id != "hareb77-2e2e0":
    sys.exit(f"FAIL: Firebase project identity changed unexpectedly: {project_id}")
if package_names != {"com.matjarharib.xkrpzm"}:
    sys.exit(f"FAIL: Firebase Android package identity changed unexpectedly: {sorted(package_names)}")

code_match = re.search(r'versionCode\s*=\s*(\d+)', source)
name_match = re.search(r'versionName\s*=\s*"([^"]+)"', source)
if not code_match or not name_match:
    sys.exit("FAIL: versionCode/versionName must be explicitly declared")
code = int(code_match.group(1))
name = name_match.group(1)
if code < 39:
    sys.exit(f"FAIL: versionCode {code} is below confirmed published release floor 39")
if code <= 0:
    sys.exit("FAIL: versionCode must be positive")
if name != f"{code}.0":
    sys.exit(f"FAIL: versionName must match the project's X.0 convention (expected {code}.0, found {name})")

print(
    "PASS: Android applicationId, namespace, Firebase project/package, "
    f"release signing invariants preserved; versionCode={code}, versionName={name}"
)
