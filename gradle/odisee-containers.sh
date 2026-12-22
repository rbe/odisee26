#!/usr/bin/env bash
# Remove the Odisee test containers, or delete images by name.
# A missing container or image is success. This script does not remove any other image.
set -eu

if [ "$#" -lt 2 ]; then
  echo 'usage: odisee-containers.sh rm|images PODMAN [IMAGE...]' >&2
  exit 1
fi

action=$1
podman=$2
shift 2

# Containers started by startLibreOffice and startMinio.
test_containers=(
  odisee-lo-test
  odisee-minio-test
)

# podman rm -f exits non-zero when the name is already gone.
remove_container() {
  local name=$1
  if "$podman" rm -f "$name"; then
    return 0
  fi
  if "$podman" container exists "$name"; then
    echo "Could not remove container ${name}" >&2
    return 1
  fi
}

remove_image() {
  local image=$1
  if "$podman" image exists "$image"; then
    "$podman" rmi "$image"
  fi
}

case "$action" in
  rm)
    for name in "${test_containers[@]}"; do
      remove_container "$name"
    done
    ;;
  images)
    if [ "$#" -eq 0 ]; then
      echo 'images needs at least one image name' >&2
      exit 1
    fi
    for image in "$@"; do
      remove_image "$image"
    done
    ;;
  *)
    echo "Unknown action ${action}" >&2
    exit 1
    ;;
esac
