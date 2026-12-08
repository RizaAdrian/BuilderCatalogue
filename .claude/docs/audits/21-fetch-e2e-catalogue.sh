#!/bin/bash
# Records the live catalogue API into src/test/resources/e2e-catalogue (subtask 21).
set -euo pipefail
A=https://d30r5p5favh3z8.cloudfront.net; D=src/test/resources/e2e-catalogue
curl -sfS -m 30 $A/api/users -o $D/users.json
curl -sfS -m 30 $A/api/sets  -o $D/sets.json
for id in $(python3 -I -c 'import json,sys;[print(u["id"]) for u in json.load(open(sys.argv[1]))["Users"]]' $D/users.json); do
  curl -sfS -m 30 $A/api/user/by-id/$id -o $D/user/$id.json; done
for id in $(python3 -I -c 'import json,sys;[print(s["id"]) for s in json.load(open(sys.argv[1]))["Sets"]]' $D/sets.json); do
  curl -sfS -m 30 $A/api/set/by-id/$id -o $D/set/$id.json; done
