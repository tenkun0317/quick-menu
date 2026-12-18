# QuickMenu マクロ動作確認テスト集

新しい検知 / 操作 / チャット / JSON / ストレージ API の挙動を確認するためのテストマクロ集です。
各マクロの **予想される挙動** を記載しているので、ゲーム内で実行して比較してください。

## 使い方

### 方法 A: インポート (一括)

`macro_tests_import.json` の中身をクリップボードにコピーし、QuickMenu メインメニュー → **Import** で貼り付けます
(インポートモードは「追加のみ (Add Only)」または「名前マージ (Merge)」を推奨)。
「Macro Tests」フォルダに 14 個のテストボタンが作成されます。

### 方法 B: 手動作成

編集モード (E) でアクションを追加 → 種類 **Macro** → 各テストのスクリプトを貼り付け → エディタの `▶ Run` でテスト実行。

## 共通の前提 (挙動に影響する仕様)

| 仕様 | 内容 |
|------|------|
| **実行時間上限** | デフォルト `macroMaxRunSeconds = 0` (**無制限**)。0 以外の値を設定すると超過時に強制停止 + `[QuickMenu]` 警告。緊急停止キー (K) は常に全域停止 + パッシブ条件も全解除 |
| **チャットレート制限** | `qm.chat` は `chatCooldownSeconds` (デフォルト 1 秒) 間隔 |
| **自分除外** | `qm.entities` / `qm.players` は自分自身を含まない |
| **読み込み済みチャンクのみ** | `qm.find_blocks` は未ロードのチャンクを見ない |
| **tick 単位実行** | マクロは 1 クライアントティックごとに 1 スライス実行。`yield` するまで同じ tick 内で後続文も実行される |
| **キーバインド経由** | `set_sneak` は `key.sneak`、`drop` は `key.drop` キーバインドを使用 (リバインド済みならそのキー) |
| **強制終了時のキー解放** | マクロが `set_sneak(true)` 中に停止 / 強制終了されても、キーは自動的に解放される |
| **パッシブ条件** | `qm.passive(fn)` でアーム → 条件 true で自動開始 / false で自動停止。ボタン再押下・`qm.stop`・K で解除。条件関数は検知のみ (アクション不可) |
| **インベントリ操作** | `qm.move_item` / `qm.pickup_slot` は容器画面を開いている間不可。スロット 0-8 ホットバー / 9-35 メイン |

---

## テスト一覧

### #1 環境情報ダンプ (World Info)

**予想**: 現在地・時刻・天候・バイオーム・光源・体力・速度・ping などがチャットに出力される。

```lua
local lines = {
    string.format("Pos: %.1f %.1f %.1f (%s)", qm.x(), qm.y(), qm.z(), qm.dimension()),
    string.format("Rot: yaw=%.0f pitch=%.0f", qm.yaw(), qm.pitch()),
    string.format("Speed: %.2f  Ground: %s", qm.speed(), tostring(qm.on_ground())),
    string.format("HP: %.0f/%.0f  Food: %d  XP: %d", qm.health(), qm.max_health(), qm.food(), qm.xp()),
    string.format("Time: %d (day=%s)  Light: %d", qm.time(), tostring(qm.is_day()), qm.light()),
    string.format("Weather: rain=%s thunder=%s", tostring(qm.is_raining()), tostring(qm.is_thundering())),
    string.format("Biome: %s", qm.biome()),
    string.format("Held: %s (count=%d)", qm.held_item(), qm.item_count(qm.held_item())),
    string.format("Ping: %dms  Tick: %d  HurtAgo: %dms", qm.ping(), qm.tick_count(), qm.time_since_hurt()),
}
for _, l in ipairs(lines) do qm.print(l) end
```

**確認ポイント**:
- 座標・次元が現在地と一致する
- `time` が 0〜23999、`is_day` が昼間なら true
- `light` が 0〜15 (洞窟内で 0 付近、屋外の昼は 15)
- `ping` が -1 (未取得) または妥当な値
- `tick_count` が実行のたびに増加する

---

### #2 エンティティレーダー (Entity Radar)

**予想**: 範囲内のエンティティが距離順に列挙される。

```lua
local mobs = qm.entities(16, nil)
qm.print(string.format("Entities within 16: %d", #mobs))
for i = 1, math.min(#mobs, 5) do
    local e = mobs[i]
    qm.print(string.format("%d. %s (%s) hp=%.0f dist=%.1f", i, e.name, e.id, e.health, e.distance))
end
```

**確認ポイント**:
- モブ / 動物 / プレイヤーが距離順に並ぶ (最大 5 件表示)
- 自分自身は含まれない
- 何もいなければ "Entities within 16: 0"
- `e.name` は表示名、`e.id` はレジストリ ID (`minecraft:creeper` 等)

---

### #3 プレイヤーレーダー (Player Radar)

**予想**: 範囲内の他プレイヤーが列挙される (自分除外)。

```lua
local ps = qm.players(64)
qm.print(string.format("Players within 64: %d", #ps))
for i, p in ipairs(ps) do
    qm.print(string.format("%d. %s at %.1f %.1f %.1f (dist %.1f)", i, p.name, p.x, p.y, p.z, p.distance))
end
```

**確認ポイント**:
- シングルプレイでは 0 件 (自分除外のため)
- マルチプレイでは 64ブロック以内の他プレイヤーが座標・距離付きで表示される

---

### #4 ブロックレーダー (Block Radar)

**予想**: 足元ブロックと、範囲内の指定 ID ブロック一覧が表示される。

```lua
local below = qm.block_below()
if below then
    qm.print(string.format("Block below: %s at (%d, %d, %d)", below.id, below.x, below.y, below.z))
end

local stones = qm.find_blocks("stone", 8)
qm.print(string.format("Stone within 8: %d found", #stones))
if #stones > 0 then
    local s = stones[1]
    qm.print(string.format("Nearest stone at (%d, %d, %d) dist %.1f", s.x, s.y, s.z, s.distance))
end

local bedrock = qm.find_blocks("bedrock", 4)
qm.print(string.format("Bedrock within 4 (surface test): %d found", #bedrock))
```

**確認ポイント**:
- `block_below` は必ず何かを返す (浮いていなければ)
- 地下なら stone が大量に見つかる / 地表では数件
- **bedrock は地表 Y では 0 件のはず** (bedrock は Y=-64 付近、スキャン範囲 Y±24 外) → 0 件ならレーダーの Y 範囲が正しく機能している証拠
- 読み込み済みチャンクのみが対象

---

### #5 照準対象情報 (Target Info)

**予想**: クロスヘアが指しているエンティティ / ブロックの情報が表示される。

```lua
local ent = qm.target_entity()
local blk = qm.target_block()
if ent then
    qm.print(string.format("Target entity: %s (%s) hp=%.0f dist=%.1f", ent.name, ent.id, ent.health, ent.distance))
else
    qm.print("Target entity: none")
end
if blk then
    qm.print(string.format("Target block: %s at (%d, %d, %d) dist=%.1f", blk.id, blk.x, blk.y, blk.z, blk.distance))
else
    qm.print("Target block: none")
end
```

**確認ポイント**:
- モブに照準 → entity 情報、ブロックに照準 → block 情報
- 空を向けている場合どちらも none
- 距離が妥当な値

---

### #6 自動で食べる (Auto-Eat)

**予想**: 空腹度が低く、インベントリにパンがあれば食べる。

```lua
if qm.food() >= 18 then
    qm.print("Not hungry, skip")
elseif qm.item_count("minecraft:bread") > 0 then
    local slot = qm.equip("minecraft:bread")
    if slot >= 0 and slot < 9 then
        -- equip はホットバーのスロットを選択済み (ストレージ内なら空のホットバーへ自動移動)
        if qm.use_item() then
            qm.print("Used bread (slot " .. slot .. "), waiting for eat to finish...")
            qm.wait_ticks(40)  -- 食べ切りは約 32 tick
            qm.print("Food now: " .. qm.food())
        else
            qm.print("use_item FAILED (food=" .. qm.food() .. ") - full or on cooldown?")
        end
    else
        qm.print("Bread in storage (slot " .. slot .. ") - hotbar full, cannot equip")
    end
else
    qm.print("No bread in inventory")
end
```

**確認ポイント**:
- 満腹なら "Not hungry, skip"
- パンがストレージ (slot 9 以降) にあっても **空のホットバー スロットへ自動移動** されて食べる (v0.5 修正)
- `qm.use_item()` は使用成功 (Success) 時のみ true。満腹 / クールダウン中は false → "use_item FAILED" と表示される
- **v0.5.2 修正**: 旧バージョンは `use_item` が true を返しても食べ切りが完了しなかった (使用キーが物理押されていないと `handleKeybinds` が毎ティック RELEASE_USE_ITEM を送ってサーバー側で使用をキャンセルしていたため)。現在は使用中のみ自動解放を抑制するホールド (`MacroUseHold` + Mixin) が働き、**食べ切り (約 32 tick) が完了して空腹度が上がる**
- 食べた後は 40 tick 待って空腹度の変化を確認 (食べ切りは約 32 tick)
- ホットバーが埋いていて移動できない場合のみ "hotbar full"

---

### #7 自動攻撃 (Auto-Attack)

**予想**: 最も近い敵性モブに向きを合わせてから攻撃する。

```lua
local target = qm.nearest_entity(nil, 10)
if not target then
    qm.print("No entity within 10")
else
    qm.look_at(target.x, target.y + 1, target.z)
    qm.wait_ticks(2)  -- crosshairPickEntity の更新を待つ (重要!)
    if qm.attack() then
        qm.print(string.format("Attacked %s (dist %.1f)", target.name, target.distance))
    else
        qm.print("Attack failed - no crosshair target")
    end
end
```

**確認ポイント**:
- **`look_at` → `wait_ticks(2)` → `attack` の順序が重要**。同じ tick 内で attack すると crosshairPickEntity がまだ更新されておらず、攻撃が外れる / 失敗する
- 敵がいなければ "No entity within 10"
- 攻撃後、モブに被弾演出 (damage flash) が表示される

---

### #8 スニークトグル (Sneak Toggle)

**予想**: 2 秒間スニーク状態を維持 → 解除。

```lua
qm.set_sneak(true)
qm.print("Sneaking for 2 seconds...")
qm.wait(2)
qm.set_sneak(false)
qm.print("Sneak released")
```

**確認ポイント**:
- 実行中スニーク状態になる (速度慢化、崖から落ちない、name tag が薄くなる)
- 2 秒後に解除される
- **強制終了テスト**: 実行中に緊急停止キー (デフォルト K) を押しても、スニークが解除されること (キーが押されたまま固まらない)

---

### #9 チャット待機 (Chat Wait)

**予想**: "help" を含むチャットメッセージを最大 30 秒待機 → 表示。

**注意**: デフォルトの実行時間上限は 0 (無制限) のため、30 秒待機もそのまま完走します。
`macroMaxRunSeconds` に 10 などを設定している場合、該当チャットが来ない場合は 10 秒目で
`[QuickMenu]` の run_limit 警告 + 強制終了になります (上限機能の確認も兼ねています)。

```lua
local last = qm.last_chat()
if last then
    qm.print(string.format("Last chat: [%s] %s", last.sender, last.text))
end

qm.print("Waiting for chat containing 'help' (30s)...")
local msg = qm.wait_chat("help", 30)
if msg then
    qm.print(string.format("Matched: [%s] %s", msg.sender, msg.text))
else
    qm.print("No match within 30s")
end
```

**確認ポイント**:
- 直近のチャット (最大 64 件バッファ) から `last_chat` が取得できる
- "help" を含むメッセージを送信すると即反応 (自身でも可)
- 30 秒以内に該当がなければタイムアウト (nil)
- パターンは Java 正規表現 (無効な正規表現ならリテラル部分一致)

---

### #10 永続ストレージ (Storage Counter)

**予想**: 実行回数をカウントし、ゲーム再起動後も保持される。

```lua
local count = tonumber(qm.storage.get("test_counter")) or 0
count = count + 1
qm.storage.set("test_counter", tostring(count))
qm.print(string.format("Run count: %d", count))

local all = qm.storage.all()
local keys = {}
for k in pairs(all) do table.insert(keys, k) end
qm.print("Storage keys: " .. table.concat(keys, ", "))
```

**確認ポイント**:
- 実行のたびにカウントが増加する
- ゲームを再起動しても値が保持される (`config/quickmenu_storage.json`)
- 2 回目の実行で "Storage keys: test_counter" と表示される

---

### #11 JSON ラウンドトリップ (JSON Round-Trip)

**予想**: Lua テーブル → JSON → Lua テーブル の変換が成功する。

```lua
local data = {name = "steve", hp = 20, items = {"sword", "bread"}, flag = true}
local json = qm.json_encode(data)
qm.print("Encoded: " .. json)

local decoded = qm.json_decode(json)
qm.print(string.format("Decoded: name=%s hp=%s items[1]=%s flag=%s",
    tostring(decoded.name), tostring(decoded.hp), tostring(decoded.items[1]), tostring(decoded.flag)))

-- 不正な JSON はエラーになる
local ok, err = pcall(qm.json_decode, "{invalid")
qm.print("Invalid JSON error: " .. tostring(not ok))
```

**確認ポイント**:
- `json` が妥当な JSON 文字列 (`{"name":"steve","hp":20,...}`)
- `decoded` のフィールドが original と一致 (数値は 20.0 として返るが、`== 20` の比較は一致する)
- 配列は 1-based で復元される (`items[1]` = "sword")
- 不正な JSON は Lua エラーになる (pcall で捕まる)
- **注意**: キーの順序は保証されない (ハッシュ順)

---

### #12 レーダー警報ループ (Radar Alert Loop)

**予想**: 1 秒ごとにクリーパーをスキャン → 検出したら通知。

**注意**: デフォルトの実行時間上限は 0 (無制限) のため、50 秒のループもそのまま完走します。
`macroMaxRunSeconds` に有限の値 (例: 10) を設定している場合は、その値で強制終了されます
(上限機能の確認も兼ねています)。

```lua
qm.print("Radar alert started (1s interval, 30 iterations)")
for i = 1, 30 do
    local creepers = qm.entities(16, "minecraft:creeper")
    if #creepers > 0 then
        local nearest = creepers[1]
        qm.notify(string.format("ALERT: %d creeper(s)! Nearest at %.1f blocks", #creepers, nearest.distance))
    end
    qm.wait(1)
end
qm.print("Radar alert finished")
```

**確認ポイント**:
- デフォルト (無制限) なら 30 回完走して "finished"
- `macroMaxRunSeconds` に有限の値 (例: 10) を設定している場合、その値で `[QuickMenu]` に run_limit 警告 + 強制終了
- クリーパーが 16ブロック以内にいる間、1 秒ごとに `qm.notify` (プレフィックスなしのチャットメッセージ)
- 実行中 `tick_count` が継続的に増加する

---

### #13 パッシブ条件 (Passive Auto-Eat)

**予想**: 初回実行で条件がアームされ、以降は空腹度が 8 未満になるたびにマクロが自動実行され、
**満腹 (空腹度 8 以上) になるまで**パンを食べる。各パンの後に空腹度の変化 (`food X -> Y`) を表示する。
満腹になって条件が false になると、マクロは猶予内に自然終了し clean に停止する。

```lua
-- 条件をアームする (毎回実行され再登録される)
qm.passive(function() return qm.food() < 8 end)

-- 空腹なら食べる: 満腹 (food >= 8) になるまで、または食べられなくなるまで
if qm.food() < 8 then
    local eaten = 0
    local fails = 0
    while qm.food() < 8 do
        -- パンがない間: パン入手を待機する (マクロは生存を維持し、パンを見つけたら即食べる)。
        --これで「条件 true のままマクロが終わると再トリガーされない」デッドロックを回避
        if qm.item_count("minecraft:bread") == 0 then
            qm.print("Passive eat: out of bread, waiting for bread...")
            while qm.item_count("minecraft:bread") == 0 and qm.food() < 8 do
                qm.wait_ticks(40)  -- 2 秒ごとに再チェック
            end
            if qm.food() >= 8 then break end  -- 待ち間に満腹になった (他の食べ物を食べた)
        end
        local slot = qm.equip("minecraft:bread")
        if slot < 0 then
            break  -- パンがなくなった
        elseif slot >= 9 then
            qm.print("Passive eat: hotbar full, cannot equip")
            break
        end
        qm.wait_ticks(1)
        if qm.use_item() then
            fails = 0
            eaten = eaten + 1
            qm.print(string.format("Passive eat: eating bread %d (slot %d)", eaten, slot))
            -- 食べ切り (約 32 tick) を空腹度のポーリングで待つ。
            -- エンジンの猶予 (4 tick) により、自動停止が発火する前に完了情報を出力できる
            local before = qm.food()
            local raised = false
            for t = 1, 25 do
                qm.wait_ticks(1)
                local f = qm.food()
                if f > before then
                    qm.print(string.format("Passive eat: food %d -> %d", before, f))
                    raised = true
                    break
                end
            end
            if not raised then
                qm.print(string.format("Passive eat: food still %d (eat interrupted?)", qm.food()))
            end
        else
            fails = fails + 1
            qm.print(string.format("Passive eat: use_item failed (%d/3, food=%d)", fails, qm.food()))
            if fails >= 3 then
                qm.print("Passive eat: use_item keeps failing, stopping")
                break
            end
            qm.wait_ticks(10)
        end
    end
    if qm.food() >= 8 then
        qm.print(string.format("Passive eat: done! food=%d (ate %d bread)", qm.food(), eaten))
    else
        qm.print(string.format("Passive eat: stopped, food=%d (ate %d bread)", qm.food(), eaten))
    end
else
    qm.print(string.format("Passive eat: armed, food=%d (condition false)", qm.food()))
end
```

**確認ポイント**:
- 初回実行: 満腹なら "armed, condition false" と表示され、マクロは終了するが条件は登録されたまま
- 以降、空腹度が 8 未満になったティックでマクロが**自動起動** → **満腹になるまで**パンを食べる
  ( equip がストレージから空のホットバーへ自動移動する v0.5 修正により、パンの場所を気にしなくてよい)
- 各パンの後に `food X -> Y` と空腹度の変化が表示される (例: `food 0 -> 5` → `food 5 -> 10`)
- **v0.5.3**: 最後のパンで満腹 (food >= 8) になったティックで条件が false になるが、エンジンの
  **猶予 (4 tick)** によりマクロは即 kill されず、猶予内に loop を抜けて `done! food=10 (ate 2 bread)`
  を表示して **clean に自然終了**する (v0.5.2 までは自動停止に先回りされて無言で kill されていた)
- パンがなくなった場合: "out of bread, waiting for bread..." と表示して**マクロは生存を維持しパンを待機**。
  パンを見つけたら即食べる (デッドロック回避 — 条件 true のまま終了して再トリガーされない問題なし)
- `qm.use_item()` が false が 3 回続くと "use_item keeps failing, stopping" で終了
- ボタンを再押下するとアーム解除 (それ以降自動起動しない)。`K` でも全解除
- 条件関数内でアクション (`qm.use_item` など) を呼ぶのは不可 (検知のみ)
- 条件関数がエラーを投げると `[QuickMenu]` に passive_error 表示 + 自動解除される

---

### #14 インベントリ操作 (Inventory Move + Cursor)

**予想**: ストレージ内の最初のアイテムが空のホットバー スロットへ移動する。
その後 `pickup_slot` でホットバー 0 番をカーソルに拾い、もう一度 `pickup_slot` で戻す。

```lua
-- ストレージの非空スロットと空のホットバー スロットを探す
local inv = qm.get_inventory()
local occupied = {}
local src = nil
for _, e in ipairs(inv) do
    occupied[e.slot] = true
    if e.slot >= 9 and src == nil then src = e.slot end
end
local dst = nil
for i = 0, 8 do
    if not occupied[i] then dst = i break end
end

if src == nil or dst == nil then
    qm.print(string.format(
        "Need: item in storage (src=%s) + empty hotbar slot (dst=%s)", tostring(src), tostring(dst)))
else
    qm.print(string.format("Moving slot %d -> hotbar %d", src, dst))
    local ok = qm.move_item(src, dst)
    qm.print("move_item = " .. tostring(ok))

    qm.wait_ticks(3)  -- サーバー往復を待つ
    for _, e in ipairs(qm.get_inventory()) do
        if e.slot == src or e.slot == dst then
            qm.print(string.format("after: slot %d: %s x%d", e.slot, e.id, e.count))
        end
    end

    local cursor = qm.get_cursor()
    if cursor then
        qm.print(string.format("cursor: %s x%d (unexpected!)", cursor.id, cursor.count))
    else
        qm.print("cursor: empty (OK)")
    end
end

-- pickup_slot デモ: ホットバー 0 を拾う → 確認 → 再度 pickup_slot で戻す
if qm.pickup_slot(0) then
    local c = qm.get_cursor()
    if c then
        qm.print(string.format("picked up: %s x%d", c.id, c.count))
    end
    qm.pickup_slot(0)  -- 空スロットへの PICKUP はカーソルを置く操作
    qm.print("put back via pickup_slot(0)")
else
    qm.print("pickup_slot(0): nothing to pick (empty slot)")
end
```

**確認ポイント**:
- `move_item` は **移動元が空 / カーソルにアイテムがある場合は false** を返す (v0.5 修正。
  旧実装は移動元が空だと 2 回目の PICKUP で移動先のアイテムを拾ってしまっていた)
- 移動先が埋っていれば入れ替えになる
- 移動はクライアント本地で即反映され、サーバーには 1 tick 後に確定 (wait_ticks(3) で確認)
- **容器チェストなどを開いている間は `move_item` / `pickup_slot` は false を返す**
- `qm.pickup_slot` はスロットもカーソルも空なら false (何も起きない)
- `qm.set_cursor` はクライアント側のみの設定で、サーバーには反映されない (次回同期で上書かれる)

---

## トラブルシューティング

| 症状 | 原因 / 対処 |
|------|------------|
| マクロが一定秒で停止する | `macroMaxRunSeconds` が 0 以外に設定されている (デフォルトは 0 = 無制限) |
| `qm.chat` が反映されない | レート制限 (`chatCooldownSeconds`, デフォルト 1 秒) |
| `find_blocks` が 0 件 | 半径内に読み込み済みチャンクがない / 対象が希少。`stone` 等でテスト |
| `attack` が失敗する | `look_at` → `wait_ticks` → `attack` の順序を確認 (#7 参照) |
| `set_sneak` 後にキーが固まる | 修正済みのはず。それでもだめなら Issue へ |
| `wait_chat` が即タイムアウト | パターンが不正な正規表現 / 30 秒以内に該当メッセージがない |
| JSON のキー順がばらつく | Lua テーブルは順序保証なし。正常 |
| パッシブマクロが自動起動しない | ボタン再押下で解除している / `K` で全解除済み。再実行で再アーム |
| パッシブマクロが 1 回実行後に「ハング」したように見える | v0.5.2 以前は食べ完了で条件が反転すると無言で停止していた。現在は「パッシブ条件が解除されたため…停止しました」と通知される (正常な自動停止) |
| `use_item` が true なのに食べ切りしない | v0.5.2 で修正済み (使用キー未押下時の RELEASE_USE_ITEM 自動解放を Mixin で抑制)。それでもだめなら空腹度 / クールダウン / 容器画面を確認 |
| `move_item` が false | 容器画面を開いている / スロット番号が 0-35 の範囲外 |
| K 押下でクラッシュ | 修正済み (ConcurrentModificationException)。それでもだめなら Issue へ |
