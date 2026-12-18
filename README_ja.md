[English](README.md)

# Quick Menu (Renewed)

Minecraft用 Fabric MOD。繰り返し実行するコマンドやキーバインドをボタンに登録し、メニューから素早く実行できる。

**オリジナル (ImCodist) を、再構築した Fork。**

---

## 主な機能

| 機能 | 説明 |
|------|------|
| **フォルダ navigation** | ボタンをフォルダ分けて整理可能 |
| **パンくずリスト** | フォルダ階層を視覚的に表示 |
| **検索 (Fキー)** | ボタン名を検索して瞬時に実行 |
| **編集モード (Eキー)** | ボタンの追加・編集・削除 |
| **クイック並べ替え** | 編集モードで Ctrl+クリック |
| **クイック削除** | 編集モードで Shift+クリック |
| **離して実行** | キーを離した瞬間にアクション実行 |
| **実行モード** | ボタンごとに「1回だけ／押している間／もう一度押すまで実行」を選択可能 |
| **インポート / エクスポート** | ボタン配置をクリップボード経由で共有 (JSON + Base64) |
| **ラジアルメニュー (Rキー)** | 登録したアクションをラジアルUIで素早く選択・実行 |

---

## 使い方

1. **メニューを開く**: `G` (デフォルト) — もう一度押すと閉じる
2. **編集モード**: `E` キー または 鉛筆アイコン
3. **検索**: `F` キー または 虫眼鏡アイコン
4. **フォルダ移動**: フォルダアイコンをクリック
5. **戻る**: パンくずリストの `Root` をクリック
6. **エクスポート**: 編集モードの `Export` ボタンでボタン配置をクリップボードにコピー
7. **インポート**: 編集モードの `Import` ボタンでクリップボードから読み込み (モード選択可)
8. **ラジアルメニュー**: `R` キー (デフォルト)。エディタでアクションに「ラジアル」をチェックし、押しながら開いて選択→離して実行

---

## 設定項目

- 1行あたりのボタン数
- 表示行数
- キーを離した時に閉じる
- アクション実行後に閉じる
- 編集アイコン非表示
- デフォルトのインポート方法 (`毎回選択する` / `すべて置き換え` / `名前一致で置き換え+追加` / `追加のみ`)
- **ラジアルメニュー**
  - 1ページあたりの最大数 (1–16)
  - 表示モード (`静的` / `動的`)
  - 半径
  - デッドゾーン半径
  - 実行時に閉じる

---

## マクロ (Lua スクリプト)

アクションに **マクロ** (Lua スクリプト) を含めることができます。コマンド・キー押下・待機・分岐・ループを 1 つのアクションにまとめられます。

1. 編集モードでアクションを追加し、種類で **Macro** を選ぶ
2. マクロエディタが開く。リアルタイムの構文チェックと `▶ Run` (テスト実行) 付き
3. ボタン・キーバインド・ラジアルメニューから、他のアクションと同じように実行できる

### クイックリファレンス (`qm` テーブル)

| 関数 | 説明 |
|------|------|
| `qm.cmd(コマンド)` | コマンド実行 (先頭 `/` は省略可) |
| `qm.chat(テキスト)` | チャット送信 (設定可能なレート制限あり) |
| `qm.key(キーバインド名)` | ゲーム内キーバインドの押下 |
| `qm.print(テキスト)` | ローカルに `[QuickMenu]` メッセージ表示 |
| `qm.wait(秒)` / `qm.wait_ticks(ティック)` | 待機 (コルーチンを yield する) |
| `qm.exit()` | マクロを即終了 |
| `qm.health()` / `qm.food()` / `qm.xp()` | 体力 / 空腹度 / 経験値 |
| `qm.x()` / `qm.y()` / `qm.z()` / `qm.pos()` | 座標 |
| `qm.dimension()` | 現在の次元 |
| `qm.held_item()` / `qm.item_count(ID)` | 手持ちアイテム / 所持数 |
| `qm.key_down(キーバインド名)` | キーが押されているか |
| `qm.run(マクロ名, ...)` / `qm.stop(名前)` / `qm.running(名前)` | 他マクロの開始 / 停止 / 実行中確認 |
| `qm.use_item()` / `qm.attack()` / `qm.jump()` / `qm.drop()` | 右クリック使用 (成功時のみ true — 満腹 / クールダウン中は false。使用中は自動解放を抑制するため食べ切りまで完了する) / 照準対象を攻撃 / ジャンプ / ドロップ (ドロップキー、デフォルト Q を押す) |
| `qm.select_slot(n)` / `qm.equip(ID)` | ホットバー スロット選択 (0-8) / アイテムを探して選択 — ストレージ内 (9-35) の場合は空のホットバー スロットへ自動移動してから選択 (ホットバーのスロット番号を返す。移動できない場合はストレージのスロット番号、無ければ -1) |
| `qm.set_sneak(b)` / `qm.set_sprint(b)` / `qm.set_fly(b)` | スニーク押下 / スプリント設定 / クリエイティブ飛行切替 (サーバーが拒否する場合あり) |
| `qm.look_at(x, y, z)` / `qm.yaw()` / `qm.pitch()` / `qm.rotation()` | 座標方面へ視点 / 向きの取得 |
| `qm.velocity()` / `qm.speed()` / `qm.on_ground()` / `qm.max_health()` | 移動ベクトル / 速度 / 接地判定 / 最大体力 |
| `qm.entities(半径?, 種類?)` | 範囲内エンティティ一覧 `{id, name, health, x, y, z, distance, is_hostile}` (距離順、最大 256 件)。種類は `"minecraft:creeper"` / `"creeper"` 可 |
| `qm.nearest_entity(種類?, 半径?)` | 最も近い該当エンティティ (テーブルまたは nil) |
| `qm.target_entity()` / `qm.find_entity(名前, 半径?)` / `qm.players(半径?)` | 照準のエンティティ / 名前・ID 部分一致で探索 / 範囲内プレイヤー一覧 |
| `qm.target_block()` / `qm.block_below()` | 照準のブロック / 足元のブロック (`{id, x, y, z, distance}` または nil) |
| `qm.find_blocks(ID, 半径?)` | 周囲の読み込み済みチャンク内の指定 ID ブロック一覧 (半径 ≤ 32、Y ±24、最大 512 件) — 鉱石レーダー |
| `qm.get_inventory()` | メインインベントリ一覧 `{id, count, slot}` (slot 0-8 がホットバー) |
| `qm.time()` / `qm.is_day()` / `qm.is_raining()` / `qm.is_thundering()` / `qm.biome()` / `qm.light()` | ワールド内時刻 (0-23999) / 昼判定 / 雨 / 雷雨 / バイオーム ID / 光源レベル (0-15) |
| `qm.time_since_hurt()` | 最後に被弾してから経ったミリ秒 (記録がなければ -1) |
| `qm.air()` / `qm.max_air()` | 残呼吸 (水中で減少) / 最大呼吸 (通常 300) |
| `qm.absorption()` / `qm.saturation()` | 吸収ハート (金リンゴ等) / 満腹度の saturation (0-20) |
| `qm.is_on_fire()` / `qm.is_underwater()` / `qm.is_in_water()` / `qm.is_swimming()` | 着火中 / 目が水中 / 水の中 (水面含む) / 泳いでいる |
| `qm.is_fall_flying()` / `qm.is_sneaking()` / `qm.is_sprinting()` | エリトラでグライディング / スニーク / スプリント |
| `qm.is_on_ladder()` / `qm.is_riding()` | はしご / つる 登り / 乗り物や mob に乗車 |
| `qm.game_mode()` | ゲームモード文字列 (`survival` / `creative` / `adventure` / `spectator`) |
| `qm.facing()` / `qm.distance_to(x, y, z)` | 方角 (8 方: `south` / `south_west` / … / `north_east`) / 座標までの距離 |
| `qm.set_rotation(yaw, pitch)` | 視点 (体) の回転を度数法で直接設定 (look_at の補完) |
| `qm.sound(id, pitch?, volume?)` | クライアント側でサウンド再生 (聞こえるのは自分だけ。`entity.experience_orb.pickup` 等の短縮 ID も可)。不明な ID は false |
| `qm.actionbar(text)` | アクションバー (ホットバー上) にテキスト表示 |
| `qm.item_damage(slot?)` | スタックの耐久値 `{damage, max, remaining}` (空 / 耐久値無しのアイテムは nil。slot 0-35、省略 = 手持ち) |
| `qm.item_name(slot?)` | スタックの表示名 (カスタム名含む)、空なら nil |
| `qm.item_enchants(slot?)` | エンチャント一覧 `{id, level}` リスト、空スロットなら nil |
| `qm.look_at_entity(name?, radius?)` | `name` に一致する最近傍エンティティ (nil = 任意、id/表示名の部分一致) の目線へ視点を向ける、radius 既定 32 |
| `qm.attack_entity(name?, radius?)` | 最近傍の一致エンティティを攻撃 (radius 既定 8)。成立判定はサーバー側 (射程検証等) |
| `qm.raycast(maxDistance?)` | クロスエイブが捉えているもの: `{type="entity"\|"block", entity?, block?, face?}` または nil (ブロックは `maxDistance` まで、既定 32) |
| `qm.use_block()` | クロスエイブのブロックを右クリック — 手持ちブロック設置 / ドア・箱を開ける / ボタン等 (成功時 true) |
| `qm.mine_block(holdSeconds?)` | 攻撃キー押しっぱなしでクロスエイブのブロックを採掘。標的が変わしたら (破壊完了) または `holdSeconds` (既定 10) でリターン |
| `qm.close_screen()` | 開いている GUI 画面 (箱等) を閉じる |
| `qm.chat_count()` / `qm.chat_at(i)` / `qm.last_chat()` | 取得済みチャット履歴 (直近 64 件、`{text, sender, time}`) |
| `qm.wait_chat(パターン, 秒?)` | パターン (Java 正規表現、失敗時はリテラル部分一致) に一致するチャットまで yield 待機。一致 or タイムアウト nil |
| `qm.notify(テキスト)` | `[QuickMenu]` プレフィックスなしのチャットメッセージ表示 |
| `qm.ping()` / `qm.tick_count()` / `qm.time_ms()` | サーバー ping (ms) / Mod ティック数 / エポック ミリ秒 |
| `qm.json_encode(値)` / `qm.json_decode(文字列)` | Lua テーブル ↔ JSON 文字列 (`tellraw` 生成に便利) |
| `qm.storage.get(k)` / `.set(k, v)` / `.del(k)` / `.all()` | ゲームをまたいで保持される永続キーバリューストア (値は文字列) |
| `qm.move_item(移動元, 移動先)` / `qm.pickup_slot(スロット)` | インベントリスロット (0-8 ホットバー / 9-35 メイン) の移動・入れ替え (移動元が空 or カーソルにアイテムがある場合は false) / スロットのスタックをカーソルに拾う (何も起きない場合は false。どちらも容器画面を開いている間は不可) |
| `qm.get_cursor()` / `qm.set_cursor(ID, 個数?)` | カーソル上のアイテム取得 (`{id, count}` or nil) / 設定 — **クライアント側のみの設定でサーバーには反映されない** (次回同期で上書かれる) |
| `qm.passive(fn)` / `qm.passive(nil)` | パッシブ条件のアーム: `fn()` が true になった時点でマクロを自動開始、false に戻ったら自動停止 (猶予あり — 「満腹になるまで食べる」のようなマクロが clean に完了できる)。`nil` で解除。ボタン再押下でも解除、`K` で全解除。アーム中ボタンは琥珀色 ◐ バッジ (実行中は緑 ▶) |

標準 Lua ライブラリ (`math` / `string` / `table` / `coroutine` など) は使用可能。ファイル・OS アクセス (`io` / `os` / `require` / `loadfile`) はサンドボックスで除去されています。

> **注意:** チャットはクライアント側で取得します (直近 64 件)。`qm.entities` / `qm.find_blocks` は読み込み済みチャンクとエンティティが対象です — 壁越し X-ray ではなく検知です。

### 例

```lua
-- 体力が少なければ回復
if qm.health() < 10 then
  qm.cmd("/heal")
  qm.print("回復しました")
end

-- 無限ループ: ネザーにいる間 5 秒ごとに座標を送信
while true do
  if qm.dimension() == "minecraft:the_nether" then
    qm.cmd("tellraw @a {\"text\":\"" .. qm.pos() .. "\"}")
  end
  qm.wait(5)
end

-- 自動で食べる: 空腹なら食べる (equip がストレージから空のホットバーへ自動移動する)
if qm.food() < 8 then
  local slot = qm.equip("minecraft:bread")
  if slot >= 0 and slot < 9 and qm.use_item() then
    qm.print("食べています...")
    qm.wait_ticks(40) -- 食べ切りは約 32 tick
  end
end

-- エンティティレーダー: 最も近いクリーパーに向きを合わせて攻撃
local creeper = qm.nearest_entity("creeper", 16)
if creeper then
  qm.look_at(creeper.x, creeper.y, creeper.z)
  qm.attack()
end

-- 鉱石レーダー: 周囲のダイヤを数えて tellraw で報告
local diamonds = qm.find_blocks("diamond_ore", 12)
if #diamonds > 0 then
  qm.cmd("tellraw @s " .. qm.json_encode({text = "近くのダイヤ: " .. #diamonds .. "個", color = "aqua"}))
end

-- チャット応答: "help" を含むメッセージを待機 (10 秒タイムアウト)
local msg = qm.wait_chat("help", 10)
if msg then
  qm.chat("You said: " .. msg.text)
end

-- パッシブ自動吃: 条件をアームしておくと、空腹度 8 未満になるたびに
-- マクロが自動起動してパンを食べ (リトライ付き)、満腹になれば自動停止する
qm.passive(function() return qm.food() < 8 end)
if qm.food() < 8 then
  for attempt = 1, 3 do
    local slot = qm.equip("minecraft:bread")
    if slot < 0 or slot >= 9 then break end
    qm.wait_ticks(1)
    if qm.use_item() then
      qm.wait_ticks(40) -- 食べ切りを待つ。空腹度が戻るとパッシブが自動停止 (チャットに通知)
      break
    end
    qm.wait_ticks(10)
  end
end

-- インベントリ整理: スロット 20 のスタックをホットバー 0 番へ
qm.move_item(20, 0)
```

> **ヒント:** `While Held` / `Toggle` の実行モードでは、マクロは 1 周ごとに実行されます。繰り返したい場合は、スクリプト自体に待機・ループ (例: `qm.wait(1)`) を置いてください。

### 安全対策

- 1 tick スライスあたりの命令数上限 (設定: `macroMaxStepsPerTick`) — 無限ループでのフリーズを防止
- 最大実行時間 (設定: `macroMaxRunSeconds`、デフォルト `0` = 無制限) — 値を設定すると超過時に強制停止 + チャット警告
- 緊急停止キー (デフォルト `K`) で全マクロを停止し、**パッシブ条件も全解除**
- チャットはレート制限 (設定: `chatCooldownSeconds`)

---

## 技術仕様

- **依存**: Fabric Loader, Fabric API, Fabric Language Kotlin
- **推奨**: YACL, ModMenu
- **言語**: Kotlin
- **データ保存**: JSON (Global)
- **ライセンス**: GPL-3.0

---

## リンク

- [Modrinth](https://modrinth.com/mod/quick-menu-renewed)
- [Repository](https://github.com/tenkun0317/quick-menu)
- [Report Issues](https://github.com/tenkun0317/quick-menu/issues)
