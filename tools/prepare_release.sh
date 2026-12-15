#!/bin/bash

set -euo pipefail

VERSION=${1-}
REQUIRED_TOOLS="sed git mvn gh"

if [[ -z "$VERSION" ]]; then
  echo "Missing version parameter. Usage: $0 VERSION"
  exit 1
fi

for tool in $REQUIRED_TOOLS; do
  if ! command -v "$tool" >/dev/null 2>&1; then
    echo "This script requires '$tool', but it is not installed."
    exit 1
  fi
done

if [[ -n "$(git status --porcelain)" ]]; then
  echo "Cannot prepare release: working tree is not clean."
  exit 1
fi

git fetch --all --tags

if git show-ref --verify --quiet "refs/tags/$VERSION"; then
  echo "Cannot prepare release, a release for $VERSION already exists"
  exit 1
fi

next_version=""
if [[ "$VERSION" =~ -(alpha|beta|M|RC)[0-9]*$ ]]; then
  next_version="${VERSION%%-*}"
fi

git checkout main
git pull --ff-only origin main

release_branch="prepare-release-$VERSION"
git checkout -b "$release_branch"

mvn versions:set -DnewVersion="$VERSION" versions:commit

sed -i '' "s/^\([[:blank:]]*\)<tag>.*/\1<tag>$VERSION<\/tag>/" pom.xml
sed -i '' "s/^\([[:blank:]]*\)<version>.*/\1<version>$VERSION<\/version>/" README.md

git commit -a -m "Release $VERSION version"

git tag -a "$VERSION" -m "$VERSION"

if [[ -n "$next_version" ]]; then
  mvn versions:set -DnewVersion="$next_version-SNAPSHOT" versions:commit
else
  mvn versions:set -DnextSnapshot=true versions:commit
fi

git commit -a -m "Update version to next snapshot version"
git push --no-follow-tags --set-upstream origin "$release_branch"

pr_body=$(cat <<EOF
Once this PR is merged, push the signed version tag to start the release pipeline:

\`\`\`bash
git push origin tag $VERSION
\`\`\`

Do NOT use "Squash and merge" or "Rebase and merge".
EOF
)

pr_link="$(gh pr create \
  --base "main" \
  --head "$release_branch" \
  --title "Prepare release $VERSION" \
  --body "$pr_body")"

echo "Visit the link below to see the release PR:"
echo "  $pr_link"
echo "Once it is merged, push the signed version tag to start the release pipeline:"
echo "  git push origin tag $VERSION"

git checkout main
