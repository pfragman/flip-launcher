#!/usr/bin/env bash
# Stops a release whose tag and version numbers do not fit together.
# Usage: tools/release/check_version.sh v1.1.0 [main branch, origin/main by default]
set -euo pipefail

tag="$1"
main="${2:-origin/main}"
build_file=app/build.gradle.kts

fail() {
    echo "$1" >&2
    exit 1
}

version_code() { # reads a build file
    sed -nE 's/^ *versionCode = ([0-9]+).*/\1/p'
}

name="$(git show "$tag:$build_file" | sed -nE 's/^ *versionName = "([^"]+)".*/\1/p')"
code="$(git show "$tag:$build_file" | version_code)"
[[ -n "$name" && -n "$code" ]] || fail "Found no versionName or versionCode in $build_file."

[[ "$tag" == "v$name" ]] || fail "The tag is $tag, but versionName is $name. Tag it v$name or change versionName."

git merge-base --is-ancestor "$tag" "$main" || fail "The commit of $tag is not on $main."

if previous="$(git describe --tags --abbrev=0 --match 'v*' "$tag^" 2>/dev/null)"; then
    previous_code="$(git show "$previous:$build_file" | version_code)"
    ((code > previous_code)) || fail "versionCode is $code, but $previous already had $previous_code. Raise it."
fi

echo "$tag: version $name, code $code"
