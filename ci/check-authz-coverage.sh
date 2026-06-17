#!/usr/bin/env bash
#
# AIDLC gate for spec SEC-001: every @PreAuthorize-guarded REST controller must have a
# negative-authorization test (a test that references the controller and asserts
# status().isForbidden()). Fails CI when a guarded controller is added without one.
#
# Heuristic (intentionally simple, not bulletproof): a controller is "covered" if some test
# file both references the controller's class name and contains `isForbidden`.
#
set -euo pipefail

CONTROLLER_DIR="src/main/java/org/springframework/samples/petclinic/rest/controller"
TEST_DIR="src/test/java/org/springframework/samples/petclinic/rest/controller"

missing=0
while IFS= read -r file; do
    name="$(basename "$file" .java)"
    if grep -rlF "$name" "$TEST_DIR" 2>/dev/null | xargs -r grep -lq "isForbidden" 2>/dev/null; then
        echo "OK   $name"
    else
        echo "GAP  $name  -> no wrong-role/403 test found"
        missing=1
    fi
done < <(grep -rlF "@PreAuthorize" "$CONTROLLER_DIR" | sort)

echo ""
if [ "$missing" -ne 0 ]; then
    echo "FAIL: each @PreAuthorize-guarded controller needs a wrong-role -> 403 test (spec SEC-001)."
    exit 1
fi
echo "PASS: all guarded controllers have negative-authorization coverage."
