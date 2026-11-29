#!/usr/bin/env python3
"""Reads or writes one Firebase Remote Config parameter through the REST API.

    remote-config-parameter.py get NAME            prints the current default value, or nothing
    remote-config-parameter.py set NAME VALUE      publishes VALUE as a JSON-typed parameter
    remote-config-parameter.py set NAME VALUE --dry-run   asks Firebase to validate, publishes nothing

The service account key is the JSON in $FIREBASE_SERVICE_ACCOUNT, and needs the Firebase Remote
Config Admin role. Remote Config has no draft for API writes: a real `set` goes live at once.
Only the named parameter changes; the rest of the template, conditions included, is sent back as
fetched, and the ETag makes the write fail rather than overwrite a change made in between.
"""

import json
import os
import sys

import requests
from google.auth.transport.requests import Request
from google.oauth2 import service_account

SCOPE = "https://www.googleapis.com/auth/firebase.remoteconfig"
BASE = "https://firebaseremoteconfig.googleapis.com/v1/projects/{project}/remoteConfig"


def session():
    info = json.loads(os.environ["FIREBASE_SERVICE_ACCOUNT"])
    creds = service_account.Credentials.from_service_account_info(info, scopes=[SCOPE])
    creds.refresh(Request())
    http = requests.Session()
    http.headers["Authorization"] = f"Bearer {creds.token}"
    return http, BASE.format(project=info["project_id"])


def fetch(http, url):
    response = http.get(url, headers={"Accept-Encoding": "gzip"}, timeout=30)
    response.raise_for_status()
    return response.json(), response.headers["ETag"]


def main(argv):
    if len(argv) >= 2 and argv[0] == "get":
        http, url = session()
        template, _ = fetch(http, url)
        parameter = template.get("parameters", {}).get(argv[1])
        if parameter:
            print(parameter.get("defaultValue", {}).get("value", ""))
        return 0
    if len(argv) >= 3 and argv[0] == "set":
        name, value = argv[1], argv[2]
        json.loads(value)  # a malformed value must not reach the app
        http, url = session()
        template, etag = fetch(http, url)
        parameter = template.setdefault("parameters", {}).setdefault(name, {})
        parameter["defaultValue"] = {"value": value}
        parameter["valueType"] = "JSON"
        response = http.put(
            url,
            params={"validateOnly": "true"} if "--dry-run" in argv else None,
            headers={"If-Match": etag, "Content-Type": "application/json; UTF8"},
            data=json.dumps(template),
            timeout=30,
        )
        if not response.ok:
            print(f"{response.status_code}: {response.text}", file=sys.stderr)
            return 1
        print(("validated" if "--dry-run" in argv else "published") + f" {name}")
        return 0
    print(__doc__, file=sys.stderr)
    return 2


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
