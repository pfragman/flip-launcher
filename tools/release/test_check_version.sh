#!/usr/bin/env bash
# Runs check_version.sh against small throwaway repositories. Usage: tools/release/test_check_version.sh
set -uo pipefail

script="$(cd "$(dirname "$0")" && pwd)/check_version.sh"
work="$(mktemp -d)"
trap 'rm -rf "$work"' EXIT
failures=0

commit_version() { # code name
    mkdir -p app
    printf '        versionCode = %s\n        versionName = "%s"\n' "$1" "$2" > app/build.gradle.kts
    git add . && git commit -qm "Version $2"
}

new_repo() {
    cd "$(mktemp -d "$work/XXXXXX")"
    git init -q -b main
    git config user.name test && git config user.email test@example.invalid
    git config commit.gpgsign false && git config tag.gpgsign false
}

expect() { # pass|fail, text in the output, case name, tag
    local output result=pass
    output="$(bash "$script" "$4" main 2>&1)" || result=fail
    if [[ "$result" == "$1" && "$output" == *"$2"* ]]; then
        echo "ok    $3"
    else
        echo "WRONG $3: wanted $1 with '$2', got $result: $output"
        failures=$((failures + 1))
    fi
}

new_repo; commit_version 1 1.0; git tag v1.0
expect pass "" "first release" v1.0

commit_version 2 1.1.0; git tag v1.1.0
expect pass "" "next release" v1.1.0

commit_version 10 1.2.0; git tag v1.2.0
expect pass "" "code compared as a number" v1.2.0

git tag v1.3.0
expect fail "versionName" "tag differs from versionName" v1.3.0

new_repo; commit_version 5 1.0; git tag v1.0; commit_version 5 1.1; git tag v1.1
expect fail "versionCode" "versionCode not raised" v1.1

new_repo; commit_version 1 1.0; git checkout -q -b side; commit_version 2 1.1; git tag v1.1
expect fail "main" "commit is not on main" v1.1

exit "$((failures > 0))"
