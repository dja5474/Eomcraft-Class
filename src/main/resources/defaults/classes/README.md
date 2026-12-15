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
| `passive`, `skill` | 패시브와 스킬. 패시브는 아래 표의 `id`를 적으면 실제로 작동하고, 스킬은 지금은 화면 표시만 됩니다. 하나면 `{...}`, 여러 개면 `[{...}, {...}]`. `name`, `description`, `icon`(아이템 id), `cooldown`(틱 또는 `90s`, `2m`, `1m30s`), `drawback`(true면 단점으로 빨갛게 표시), `id`, `values`(아래 참고). |
| `hidden` | 메뉴에 안 보임. `/eomclass set` 으로는 줄 수 있습니다. |
| `enabled` | `false` 면 직업을 끕니다. |

## 작동하는 패시브

`passive` 에 `id` 를 적으면 켜지고, 지우면 꺼집니다. `values` 로 수치를, `cooldown` 으로 쿨타임을 바꿀 수 있고, 생략한 값은 기본값을 씁니다.
`description` 은 화면에 보이는 글일 뿐이므로 수치를 바꾸면 함께 고쳐 주세요. 아군은 Eomcraft-Tweaks 파티(FTB Teams)의 팀원입니다.

```json
"passive": [
  { "id": "backstab", "name": "급소 찌르기", "description": "...", "icon": "minecraft:iron_sword", "cooldown": "15s", "values": { "damage": 0.5, "invisible_seconds": 2 } }
]
```

| `id` | 이름 | 효과 | `values` 기본값 |
| --- | --- | --- | --- |
| `backstab` | 급소 찌르기 | 뒤에서 때리거나 투명 상태의 첫 타격 피해 +50%. 처치 시 2초 투명 (쿨타임 15초) | `damage` 0.5, `invisible_seconds` 2 |
| `oath_of_light` | 빛의 맹세 | 방패로 막으면 자신과 주변 6칸 아군에게 흡수 2칸 (쿨타임 8초) | `range` 6, `absorption` 4, `seconds` 10 |
| `blood_frenzy` | 피의 광란 | 잃은 체력 10%당 공격 속도 +3% | `attack_speed_per_10` 0.03 |
| `spell_sword` | 주문 검 | 주문 시전 후 5초 안의 다음 검격에 주문력에 비례한 추가 피해 | `seconds` 5, `damage` 0.3 |
| `keep_distance` | 간격 유지 | 3칸 이상 떨어진 적에게 근접 피해 +20% | `distance` 3, `damage` 0.2 |
| `fracture` | 균열 | 같은 적을 4번째 때릴 때마다 1초 기절 (보스는 5초간 방어력 -20%) | `hits` 4, `stun_seconds` 1, `boss_armor_reduction` 0.2, `boss_seconds` 5 |
| `soul_harvest` | 영혼 수확 | 처치 시 영혼 1개 (최대 10), 개당 낫 피해 +2%. 치명상을 입으면 10개를 소모해 체력 30%로 생존 (쿨타임 5분) | `max_souls` 10, `damage_per_soul` 0.02, `revive_health` 0.3 |
| `one_strike` | 일도 | 왼손이 비어 있으면 3초간 공격하지 않은 뒤의 첫 타격이 확정 치명타 | `seconds` 3 |
| `prey_mark` | 사냥감 표식 | 맞힌 적에게 5초 동안 발광 표식. 표식 대상에게 피해 +15% | `seconds` 5, `damage` 0.15 |
| `entrenched` | 거점 사격 | 1.5초 이상 제자리에 있으면 관통 +1, 넉백 면역 | `seconds` 1.5, `pierce` 1 |
| `embers` | 잔불 | 불타는 적을 처치하면 주변 3칸의 적에게 불이 번짐 | `range` 3, `fire_seconds` 5 |
| `stone_shell` | 대지의 껍질 | 땅 위에서 주문을 시전하면 방어력 +1 (6초, 최대 5중첩) | `armor` 1, `seconds` 6, `max_stacks` 5 |
| `frostbite` | 동상 | 얼음 주문 3회 적중 시 1.5초 속박 (보스는 둔화) | `hits` 3, `window_seconds` 10, `root_seconds` 1.5, `boss_slow_seconds` 3 |
| `blood_pact` | 피의 계약 | 마나가 부족하면 체력으로 대신 시전 (마나 20당 체력 1) | `mana_per_health` 20 |
| `tailwind` | 순풍 | 낙하 피해 없음. 공중에서 바람 주문 피해 +15% | `damage` 0.15 |
| `static_charge` | 정전기 | 5초 달리면 충전. 충전된 다음 번개 주문이 주변 적 2명에게 연쇄 | `sprint_seconds` 5, `targets` 2, `range` 6, `damage` 0.5 |
| `space_echo` | 공간 잔향 | 순간이동 후 3초 안의 다음 주문 쿨타임 -30% | `seconds` 3, `cooldown_reduction` 0.3 |
| `abyssal_gaze` | 심연의 시선 | 체력이 낮을수록 엘드리치 주문력 증가 (최대 +25%) | `max_power` 0.25 |
| `soaked` | 젖은 자 | 물속이나 비에서 마나 재생 +50%. 물 주문에 맞은 적 둔화 | `mana_regen` 0.5, `slow_seconds` 3 |
| `soul_tether` | 영혼의 끈 | 소환수가 있으면 받는 피해의 15%를 소환수가 대신 받음 | `share` 0.15, `range` 32 |
| `undying_lantern` | 꺼지지 않는 등불 | 랜턴이나 횃불을 들면 자신과 주변 8칸 아군의 실명·어둠 해제. 그림자 적에게 받는 피해 -10% | `range` 8, `shadow_reduction` 0.1 |
| `overflowing_grace` | 넘치는 은총 | 자신과 아군의 초과 치유량 50%를 흡수 체력으로 전환 | `ratio` 0.5, `max_absorption` 0.5 |
| `spell_break` | 주문 파훼 | 마법 피해를 받으면 10초 안의 다음 근접 공격에 신성 추가 피해 | `seconds` 10, `damage` 0.5 |
| `elixir_mastery` | 비약 숙련 | 마시는 물약 지속시간 +30%, 투척 물약 범위 +50% | `duration` 0.3, `splash_range` 0.5 |
| `danger_sense` | 위험 감지 | 웅크리면 24칸 안의 적을 감지. 체력 30% 이하에서 이동 속도 +20% | `range` 24, `health` 0.3, `speed` 0.2 |
| `vein_sense` | 광맥 감각 | Y 0 아래에서 야간 투시. 광석 채굴 시 10% 확률로 추가 드롭 | `y` 0, `chance` 0.1 |
| `field_repair` | 현장 정비 | 모루·작업대·Create 기계 근처에서 웅크리면 들고 있는 장비 내구도가 천천히 회복 | `range` 4, `durability_per_second` 2 |
| `hearty_meal` | 든든한 한 끼 | 음식을 먹으면 주변 8칸 아군도 허기와 버프의 50%를 받음 | `range` 8, `share` 0.5 |
| `water_life` | 물살이 | 물속 호흡, 물속 채굴 감속 무시. 젖은 상태에서 피해 +15% | `damage` 0.15 |
| `bountiful_harvest` | 풍년 | 30% 확률로 작물 수확량 +1. 주변 작물 성장 가속 | `chance` 0.3, `range` 5, `growth_per_second` 5 |

데이터팩 태그로 대상을 바꿀 수 있습니다.

| 태그 | 쓰이는 곳 |
| --- | --- |
| `eomcraft_class:shadow` (entity_types) | 꺼지지 않는 등불이 피해를 줄이는 그림자 적 |
| `eomcraft_class:hand_lights` (items) | 꺼지지 않는 등불의 랜턴·횃불 |
| `eomcraft_class:repair_stations` (blocks) | 현장 정비가 작동하는 블록 |
| `eomcraft_class:scythes` (items) | 영혼 수확의 낫 (이름에 `scythe` 가 있거나 Brutality 낫이면 자동 포함) |
| `eomcraft_tweaks:bosses`, `forge:bosses` (entity_types) | 기절·속박 대신 다른 효과를 받는 보스 |

명령어: `/eomclass` (메뉴 열기), `/eomclass list`, `/eomclass of <플레이어>`,
OP 전용 `/eomclass set <플레이어> <직업> [장비지급]`, `/eomclass clear <플레이어>`, `/eomclass open <플레이어>`, `/eomclass remove [플레이어]` (직업만 삭제), `/eomclass choose [플레이어]` (직업과 반지를 처음부터 다시 고르기), `/eomclass ring <플레이어>` (반지 다시 고르기, 전에 고른 반지는 사라짐), `/eomclass reload`.
