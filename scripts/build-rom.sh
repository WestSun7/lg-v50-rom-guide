#!/usr/bin/env bash
# ROM 빌드. 사용법: LINEAGE_SRC=<LineageOS 소스 최상위> ./build-rom.sh [m 대상...]  (기본 대상: bacon)
# envsetup.sh가 정의되지 않은 변수를 쓰므로 set -u를 켜지 않습니다.
[ -n "$LINEAGE_SRC" ] || { echo "LINEAGE_SRC를 지정하세요" >&2; exit 1; }
cd "$LINEAGE_SRC" || exit 1
source build/envsetup.sh
lunch "lineage_flashlmdd-${REL:-cp2a}-userdebug" || exit 1
[ $# -gt 0 ] || set -- bacon
m "$@"
