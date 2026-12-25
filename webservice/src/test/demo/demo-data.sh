#!/bin/sh
# make demo-data runs this script with the demo folder of OrgMe as the argument
# (docs/adr/ADR-0004.md). It copies the invoice templates to the user orgme of the
# data folder, and to the files that a person uploads by hand. The other
# repositories read and write the same marker file .demo-data.
set -eu

demo=$1
templates=$(dirname "$0")

# A folder that has files and no marker can hold data of the owner.
refuse_folder_of_the_owner() {
  if [ -d "$demo" ] && [ ! -f "$demo/.demo-data" ] && [ -n "$(ls -A "$demo")" ]; then
    printf '%s\n' "demo-data: $demo has files and no .demo-data. It stays unchanged." >&2
    exit 1
  fi
}

empty_own_folders() {
  mkdir -p "$demo"
  touch "$demo/.demo-data"
  rm -rf "$demo/orgme/odisee26" "$demo/to-import/odisee26"
  mkdir -p "$demo/orgme/odisee26" "$demo/to-import/odisee26"
}

# Copies a template as its first revision, which is what POST /template/{name} does.
add_template() {
  revisions="$demo/orgme/odisee26/user/orgme/template/$1/rev"
  mkdir -p "$revisions"
  cp "$templates/$1.ott" "$revisions/1.ott"
  cp "$templates/$1.ott" "$demo/to-import/odisee26/$1.ott"
}

refuse_folder_of_the_owner
empty_own_folders
add_template demo-rechnung
add_template demo-kleinunternehmer
printf '%s\n' "demo-data: odisee26 has two invoice templates."
