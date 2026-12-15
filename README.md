# Eomcraft-Class

EOMCRAFT 모드팩용 직업 선택 모드입니다. 월드에 처음 들어가면 직업과 반지를 고르고, 직업에 맞는 능력치와 시작 장비를 받습니다.

- Minecraft 1.20.1 / Forge 47 이상
- 서버와 모든 플레이어가 같은 버전을 설치해야 합니다.

## 선택 순서

1. **직업 선택**: 카드를 넘기며 능력치, 시작 장비, 스킬을 봅니다.
2. **반지 선택**: 카드를 누르면 커지면서 설명이 나옵니다. 왼쪽 위 `← 돌아가기`로 직업을 다시 고를 수 있습니다.
3. **확인**: 고른 직업과 반지를 함께 확인합니다. `예`를 누르면 능력치, 시작 장비, 반지가 한 번에 적용됩니다.

직업이 없는 플레이어는 선택이 끝날 때까지 피해를 받지 않습니다.
스킬은 아직 화면 표시만 되고 실제 효과는 없습니다.

| 반지 | 아이템 | 필요한 모드 |
| --- | --- | --- |
| 일곱 미덕의 반지 | `covenant_of_the_seven:virtue_ring` | Covenant of the Seven |
| 일곱 저주의 반지 | `enigmaticlegacy:cursed_ring` | Enigmatic Legacy |
| 없음 | - | - |

반지는 Curios의 반지 슬롯에 장착됩니다. 모드가 없는 반지는 선택지에서 빠지고, 두 모드가 모두 없으면 반지 선택을 건너뜁니다.

Enigmatic Legacy는 첫 접속 때 저주의 반지를 따로 줍니다. 막으려면 `config/enigmaticlegacy-common.omniconf`에서 `RingoftheSevenCursesEnabled`를 `false`로 바꾸세요.

## 패시브

직업 파일의 `passive`에 `id`를 적으면 작동하는 패시브가 30개 있습니다. 목록과 수치 조절법은 [직업 파일 설명](src/main/resources/defaults/classes/README.md)에 있습니다.
주문 관련 패시브는 Iron's Spells, 아군 판정은 FTB Teams(Eomcraft-Tweaks 파티)가 있을 때 작동합니다.

## 직업 만들기

`config/eomcraft_class/classes/`의 JSON 파일 하나가 직업 하나입니다. 수정한 뒤 `/eomclass reload`를 쓰면 재시작 없이 적용됩니다.

필드 설명과 예시는 [직업 파일 안내](src/main/resources/defaults/classes/README.md)에 있습니다.

## 명령어

| 명령어 | 권한 | 설명 |
| --- | --- | --- |
| `/eomclass` | 모두 | 직업 메뉴 열기 |
| `/eomclass list` | 모두 | 직업 목록 |
| `/eomclass of <플레이어>` | 모두 | 플레이어의 직업 보기 |
| `/eomclass choose [플레이어]` | OP | 직업과 반지를 처음부터 다시 고르기 |
| `/eomclass remove [플레이어]` | OP | 직업만 삭제 (선택 창은 뜨지 않음) |
| `/eomclass ring <플레이어>` | OP | 반지만 다시 고르기 |
| `/eomclass set <플레이어> <직업> [장비지급]` | OP | 직업 지정 |
| `/eomclass clear <플레이어>` | OP | 직업을 지우고 바로 다시 고르기 |
| `/eomclass open <플레이어>` | OP | 직업 메뉴 열어 주기 |
| `/eomclass reload` | OP | 직업 파일 다시 읽기 |

반지를 다시 고를 때 다른 선택지를 고르면, 전에 고른 반지는 슬롯에서 사라집니다.

## 설정

- `config/eomcraft_class-common.toml`: 직업 변경 허용(`allowReselection`), 직업을 바꿀 때 장비 다시 지급(`kitOnChange`), 선택 알림, 선택 중 보호
- `config/eomcraft_class-client.toml`: 화면 움직임 줄이기, 소리 크기, 캐릭터 미리보기, 스킬 칸 위치

## 빌드

JDK 17이 필요합니다. 다른 모드의 jar는 저장소에 없으므로, 아래 파일을 받아 `libs/`에 넣어 주세요.

- `curios-5.14.1.jar` (Curios Forge 1.20.1용 5.14.1)
- `irons_spellbooks-1.20.1-3.16.3.jar`
- `ftb-teams-forge-2001.3.2.jar`

```sh
./gradlew build
```

결과물은 `build/libs/`에 생깁니다.
