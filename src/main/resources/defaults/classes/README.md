# 직업 파일 (Eomcraft-Class)

이 폴더의 `*.json` 파일 하나가 직업 하나입니다. 파일 이름이 직업 id가 됩니다 (`north_mage.json` → `north_mage`).
소문자 `a-z 0-9 _ - .` 만 쓰세요. 파일 이름을 바꾸면 id가 바뀌어서, 예전 id를 고른 플레이어는 직업을 잃습니다.

수정한 뒤 `/reload` 또는 `/eomclass reload` 를 실행하면 재시작 없이 적용됩니다.
문제(없는 아이템, 잘못된 숫자 등)는 로그에 기록되고, OP에게 채팅으로 알려 줍니다.

```json
{
  "name": "심연술사",
  "description": "그림자의 근원을 들여다본 자.",
  "icon": "irons_spellbooks:netherite_spell_book",
  "order": 90,
  "stats": ["&a+75 최대 마나", "&c-6 최대 체력"],
  "attributes": ["irons_spellbooks:max_mana=75", "minecraft:generic.max_health=-6"],
  "main_hand": "irons_spellbooks:graybeard_staff",
  "off_hand": "",
  "head": "minecraft:leather_helmet",
  "chestplate": "",
  "leggings": "",
  "boots": "",
  "slot": ["spellbook=irons_spellbooks:copper_spell_book"],
  "items": ["minecraft:bread=6"],
  "passive": [
    { "name": "심연의 눈", "description": "패시브 설명", "icon": "minecraft:ender_eye" }
  ],
  "skill": [
    { "name": "심연 폭발", "description": "스킬 설명", "icon": "minecraft:echo_shard", "cooldown": "12s" }
  ]
}
```

모든 필드는 생략할 수 있습니다.

| 필드 | 뜻 |
| --- | --- |
| `name`, `description` | 일반 글자 (`&` 색 코드 가능) 또는 JSON 텍스트 컴포넌트. |
| `icon` | 직업 이름 옆 아이콘. **게임 안의 아이템 id만** 쓸 수 있습니다 (`namespace:item`, `{nbt}` 가능). 비우면 주 손 → 첫 방어구 → 첫 아이템 순으로 정해집니다. |
| `order` | 작은 숫자가 먼저 나옵니다. 같으면 id 순. |
| `stats` | "능력치 변화" 칸에 보일 줄. `&a+6 최대 체력` 처럼 쓰면 값(`+6`)은 오른쪽, 이름은 왼쪽에 그려집니다. `&a`/`+` 는 초록, `&c`/`-` 는 빨강. `{"label": "최대 체력", "value": "+6", "good": true}` 형식도 됩니다. 비우면 `attributes` 에서 자동으로 만듭니다. 메뉴에서 Shift를 누르면 `attributes` 의 정확한 값이 보입니다. |
| `attributes` | 실제로 적용되는 능력치. `속성=값` 또는 `속성=값:연산`. 연산은 `addition`(기본), `multiply_base`, `multiply_total`. |
| `main_hand`, `off_hand` | 손에 드는 아이템. `namespace:item`, 선택적으로 `{nbt}`, 선택적으로 `=개수`. 칸이 차 있으면 인벤토리에 들어갑니다. |
| `head`, `chestplate`, `leggings`, `boots` | 착용 장비. `helmet` 은 `head` 와 같습니다. 실제로 입는 칸은 아이템 종류로 정해집니다. |
| `slot` | Curios 장신구. `슬롯이름=아이템`, 하나면 문자열, 여러 개면 배열. 슬롯이 없거나 맞지 않으면 인벤토리에 들어가고 로그에 남습니다. Iron's Spells 스펠북의 슬롯 이름은 `spellbook` 입니다. |
| `items` | 인벤토리에 넣어 줄 아이템. |
| `commands` | 직업을 고를 때 서버 권한으로 실행. `%player%`, `%uuid%` 가 치환됩니다. |
| `passive`, `skill` | 패시브와 스킬 (지금은 화면 표시만). 하나면 `{...}`, 여러 개면 `[{...}, {...}]`. `name`, `description`, `icon`(아이템 id), `cooldown`(틱 또는 `90s`, `2m`, `1m30s`), `drawback`(true면 단점으로 빨갛게 표시), `id`(나중에 스킬 코드와 연결할 id). |
| `hidden` | 메뉴에 안 보임. `/eomclass set` 으로는 줄 수 있습니다. |
| `enabled` | `false` 면 직업을 끕니다. |

명령어: `/eomclass` (메뉴 열기), `/eomclass list`, `/eomclass of <플레이어>`,
OP 전용 `/eomclass set <플레이어> <직업> [장비지급]`, `/eomclass clear <플레이어>`, `/eomclass open <플레이어>`, `/eomclass remove [플레이어]` (직업만 삭제), `/eomclass choose [플레이어]` (직업과 반지를 처음부터 다시 고르기), `/eomclass ring <플레이어>` (반지 다시 고르기, 전에 고른 반지는 사라짐), `/eomclass reload`.
