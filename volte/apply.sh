#!/usr/bin/env bash
# 사용법: apply.sh <LineageOS 소스 최상위 폴더>
# repo sync 뒤에 실행합니다. 이미 적용된 패치는 건너뜁니다.
set -euo pipefail
here=$(cd "$(dirname "$0")" && pwd)
top=$(cd "${1:?LineageOS 소스 폴더를 지정하세요}" && pwd)

apply() { # <패치 폴더> <프로젝트 경로>
    local dir="$top/$2" p subject
    [ -e "$dir/.git" ] || { echo "없음: $dir (repo sync를 먼저 하세요)" >&2; exit 1; }
    for p in "$here/patches/$1"/*.patch; do
        subject=$(git mailinfo /dev/null /dev/null < "$p" | sed -n 's/^Subject: //p')
        # grep -q를 파이프로 쓰면 pipefail에서 git log가 SIGPIPE로 실패한다.
        if grep -qxF "$subject" <<< "$(git -C "$dir" log -50 --format=%s)"; then
            echo "건너뜀: $2: $subject"
        else
            git -C "$dir" am -3 "$p" || { git -C "$dir" am --abort; exit 1; }
        fi
    done
}

apply v50-ims   vendor/lge/v50-ims
apply flashlmdd device/lge/flashlmdd
echo "완료"
