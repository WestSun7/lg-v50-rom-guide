# 01. 기기 정보

| 항목 | 값 | 근거 |
|---|---|---|
| 코드명 / 모델 | `flashlmdd` / LM-V500N(국내), LM-V500EM | [소스] LineageOS 위키 데이터 |
| SoC / GPU | Snapdragon 855 SM8150, 플랫폼 이름 `msmnile` / Adreno 640 | [소스] |
| RAM / 저장공간 | 6GB / 128GB | [소스] 위키 |
| 화면 | 1440×3120, P-OLED, `TARGET_SCREEN_DENSITY` 560 | [소스] |
| 커널 | 4.14 (non-GKI) | [소스] |
| 형제 기기 | `mh2lm`(G8X), `alphaplus`(G8), `betalm`(G8S). `sm8150-common`을 함께 씀 | [소스] |
| 국내판 블롭 기준 펌웨어 | `V500NO40d` (LG Android 12) | [소스] `proprietary-files.txt` |

## 파티션

[소스] `BoardConfigCommon.mk`, `fstab.qcom` 기준입니다.

- A/B 슬롯을 쓰고, **동적 파티션(super)이 아닙니다**. 별도 `vendor_boot`가 없고 리커버리는 `boot` 안에 있습니다.
- OTA 대상: `boot dtbo product system vbmeta vendor`. `system_ext`는 별도 파티션이 아니라 `/system/system_ext`입니다 **[실기기-타인]**.

| 파티션 | 크기(바이트) |
|---|---|
| boot | 100663296 |
| dtbo | 25165824 |
| system | 4022337536 |
| product | 2147483648 |
| vendor | 1782579200 |

- boot 헤더 v2, `Image.gz`, DTB는 boot 이미지 안에, DTBO는 따로 둡니다. 페이지 크기 4096, DTB 오프셋 `0x01f00000`.
- system, vendor, product는 ext4, userdata는 f2fs에 메타데이터 암호화를 씁니다.
- vbmeta는 `--flags 3`(검증 끔)으로 만듭니다.

## 부트로더와 설치

- LineageOS 위키는 이 기기를 `is_unlockable: false`로 표시합니다 **[소스]**. 공식 방법으로는 언락할 수 없다는 뜻입니다.
- EDL 모드에서 firehose와 엔지니어링 ABL을 쓰는 [커뮤니티 방법](https://forum.xda-developers.com/t/guide-lg-g8-g8x-v50-bootloader-unlock-and-magisk-root-using-firehose.4221793/)이 있고, 작성자는 V50에서 됐다고 적었습니다 **[실기기-타인]**. Android 10이 필요하고 데이터가 지워집니다. 슬롯을 잘못 바꾸면 벽돌이 될 수 있습니다. 우리는 시험하지 않았습니다.
- LineageOS를 설치하려면 LG Android 12 펌웨어가 필요합니다 **[소스]** 위키.
- 리커버리 진입: 전원을 끄고 볼륨 아래 + 전원을 누르다가, LG 로고가 나오면 전원만 잠깐 떼었다 다시 누릅니다. 공장 초기화를 묻는 화면에서 수락하면 리커버리가 설치돼 있을 때 그쪽으로 부팅됩니다 **[소스]** 위키. **리커버리가 없으면 실제로 초기화될 수 있습니다.**
- 위키에 공식 지원으로 남은 버전은 21뿐이고 관리자가 없습니다. 소스는 22.2까지 있습니다 **[소스]**.
