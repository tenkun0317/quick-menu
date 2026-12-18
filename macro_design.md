# QuickMenu マクロシステム 設計 (v0.5 — パッシブ条件 + インベントリ制御版)

> 日付: 2026-12-14
> ステータス: 実装済み (Lua 実行エンジン + 検知/操作 API 拡張 + パッシブ条件 + インベントリ制御)
> 過去版: v0.2 までの自作テキスト言語は 2026-12-01 に廃止し、Lua (luaj) に一本化した。

## 実装状況

- [x] **2026-12-18**: **v0.6.3** — マクロ API 拡張 **Batch 4**: ブロック操作 + 画面閉じ (新設 3 関数)。
  - **新操作**: `qm.use_block()` (クロスエイブのブロックを右クリック — 手持ちブロック設置 /
    ドア・箱を開ける / ボタン等。`MultiPlayerGameMode.useItemOn(LocalPlayer, InteractionHand,
    BlockHitResult)` + 既存 `hitResult` の BlockHitResult、**1.21.11 ↔ 26.2 完全一致**を javap 検証)、
    `qm.close_screen()` (開いている GUI を閉じる。`client.gui.setScreen(null)` →
    26.1 / 1.21.11 は stonecutter 既存ルールで `client.setScreen(null)`)。
  - **`qm.mine_block(holdSeconds?)`**: 攻撃キー (`key.attack`) を押しっぱなしにして
    クロスエイブのブロックを採掘。`KeybindHandler.holdKey` + `MacroExecutor.noteHeldKey`
    (set_sneak と同じ経路) で、Vanilla の handleKeybinds ループが毎ティック
    continueDestroyBlock を送る。標的 (`qm.target_block()`) の座標が変わったら (破壊完了 /
    視点逸れ) 早期リターン、`holdSeconds` (既定 10、0.05-60 クランプ) でタイムアウト。
    yield ループは wait_chat と同じパターン (`globals.yield`)、`try/finally` で
    攻撃キーの解放を保証。標的無ければキーを触らず false。
  - 調査メモ: `destroyBlock(BlockPos)` 単発では survival では continue パケットが無いため
    壊れない → キー押しっぱなし方式を採用。`useItemOn` は 3 引数版が両版一致。
  - テスト: +5 (use_block ルーティング、mine_block の標的無シ / 標的変化で解放 /
    タイムアウト解放、close_screen)。LuaMacroTest 53→58。全 5 version compile 成功。
- [x] **2026-12-18**: **v0.6.2** — マクロ API 拡張 **Batch 3**: 照準 + 戦闘 (新設 3 関数 + EntityInfo 拡張)。
  - **新操作**: `qm.look_at_entity(name?, radius?)` (name 一致の最近傍エンティティの目線へ視点を向ける。
    radius 既定 32)、`qm.attack_entity(name?, radius?)` (最近傍の一致エンティティを攻撃、radius 既定 8。
    `MultiPlayerGameMode.attack` 経由 = 既存 `qm.attack()` と同じ経路、成立判定はサーバー側)。
  - **新読み取り**: `qm.raycast(maxDistance?)` — クロスエイブが捉えているものをレイキャスト。
    `{type="entity"|"block", entity?, block?, face?}` または nil。実装は
    `LocalPlayer.raycastHitResult(float, Entity)` (**1.21.11 ↔ 26.2 で完全一致**を javap 検証) +
    `crosshairPickEntity` フォールバック。ブロックの面は `Direction.name.lowercase()`
    ("north"…"down") でバージョン非依存。
  - **EntityInfo 拡張**: `is_hostile` (`entity is Monster`、両版安定)。エンティティ系全関数
    (entities / nearest_entity / target_entity / find_entity / players / raycast) の表に付与。
  - 調査メモ: `Level.clip` は 1.21.11 / 26.2 どちらの jar にも存在せず (javap) → raycastHitResult を採用。
    `BlockHitResult` には位置 getter無いため距離は目線→ブロック中心の近似 (既存 `blockDistance`)。
  - テスト: +6 (look_at_entity 既定/引数ルーティング、attack_entity 既定半径、raycast の
    block/face/nil/entity 分岐)。LuaMacroTest 47→53。全 5 version compile 成功。
- [x] **2026-12-18**: **v0.6.1** — マクロ API 拡張 **Batch 2**: アラート + アイテム詳細 (新設 5 関数)。
  - **アラート**: `qm.sound(id, pitch?, volume?)` (クライアント側サウンド、ローカルのみ。
    `SOUND_EVENT` レジストリのキー照合で解決、短縮 ID は `minecraft:` 補完)、
    `qm.actionbar(text)` (アクションバー表示)。
  - **アイテム詳細**: `qm.item_damage(slot?)` (`{damage, max, remaining}`、耐久値なしは nil)、
    `qm.item_name(slot?)` (表示名・カスタム名含む)、`qm.item_enchants(slot?)` (`{id, level}` リスト)。
    slot は 0-35、省略 / nil = 手持ち (`Inventory.getSelectedItem`)。
  - jar 検証結果: `ItemStack.isDamageableItem / getDamageValue / getMaxDamage / getDisplayName /
    getEnchantments` と `ItemEnchantments.keySet / getLevel` は **1.21.11 ↔ 26.2 で完全一致**。
    エンチャント ID は 26.x に素の `ENCHANTMENT` レジストリ無いため `holder.unwrapKey()` (biome() と同パターン)。
    **actionbar のみ version 差異**: 26.x `sendOverlayMessage` ↔ 1.21.11 `displayClientMessage(comp, true)`
    → stonecutter 置換 1 本。サウンドは `Entity.playSound(SoundEvent, float, float)` 両版一致。
  - テスト: +7 (sound 既定値/失敗系、actionbar、item_damage 手持ち/非耐久 nil、item_name nil、
    item_enchants リスト)。LuaMacroTest 40→47。全 5 version compile 成功。
- [x] **2026-12-15**: **v0.6.0** — マクロ API 拡張 **Batch 1**: プレイヤー状態 / 視点 (新設 17 関数)。
  マクロ自体はユーザーが書く前提で、`qm.*` の道具箱を拡張する最初のバッチ。以前は一部しかも
  公開していなかったプレイヤー状態の getter と、視点操作を追加した。
  - **新規読み取り**: `qm.air()` / `qm.max_air()` (残呼吸), `qm.absorption()` (吸収ハート),
    `qm.saturation()` (saturation), `qm.game_mode()` (ゲームモード文字列), `qm.facing()` (8 方角),
    `qm.distance_to(x,y,z)` (距離)。
  - **状態フラグ**: `qm.is_on_fire()` / `qm.is_underwater()` / `qm.is_in_water()` / `qm.is_swimming()` /
    `qm.is_fall_flying()` (エリトラ) / `qm.is_sneaking()` / `qm.is_sprinting()` / `qm.is_on_ladder()` / `qm.is_riding()`。
  - **新操作**: `qm.set_rotation(yaw, pitch)` (視点直接設定、look_at の補完)。
  - 実装は `ClientLuaApi` (Mojang 公式マッピング: `getAirSupply` / `isOnFire` / `isFallFlying` / `gameMode()` 等)。
    1.21.11 ↔ 26.4 全バージョンの jar でメソッド名一致を直接検証 → **stonecutter 置換不要** (全版 compile 成功)。
  - `facing()` の yaw→8 方角変換は純粋関数 `facingFromYaw` として切り出し、単体テスト直接検証
    (境界値 22.5°/67.5°/… と負角・360° 超え)。
  - テスト: +4 (getter ルーティング、distance_to/set_rotation 引数ルーティング、facingFromYaw 変換)。LuaMacroTest 36→40。
  - 後続バッチ: B2 アラート+アイテム詳細 / B3 照準+戦闘 / B4 ブロック操作+コンテナ。
- [x] **2026-12-14**: **v0.5.3** — パッシブ自動停止の**猶予 (grace)** 方式化 + #13「満腹まで食べる」再設計。
  - **#13 の残課題** (v0.5.2 実機テストで判明): パン 1 個 (空腹度 0→5) で条件が true のままマクロが終わると
    **再トリガーされずデッドロック**、かつ最後の 1 個で満腹 (=条件 false) になったティックに**自動停止が先回りして
    無言 kill** され "done" 表示が流れない、という 2 問題があった。
  - **自動停止を猶予方式に** (`PASSIVE_STOP_GRACE_TICKS = 4`): 条件 true→false で即 `stopEntry` せず
    `Entry.stopAfterTick` を設定。マクロが猶予 (4 tick) 内に自然終了すれば **clean termination (通知なし)**、
    猶予超過でもし実行中 (無限ループ等) なら強制停止 + `passive_stop` 通知 (セーフティネット)。
    「満腹になるまで食べる」マクロは猶予内に loop を抜けて `done!` を表示して終了できる。
    (なお `wait_ticks(1)` は 2 tick ごとに再開するため、猶予 4 tick なら必ず 1 回以上再開して完了情報を出力できる)
  - **条件の振動 (true→false→true) 対策**: 猶予期限前に条件が true へ戻った場合、エントリの
    `stopAfterTick` を `null` にリセットして自動停止を取り消す。しないと期限到来で強制停止され、
    start がエッジ trigger のため二度と始まらない (デッドロック) ため。
  - **#13 を「満腹まで食べる」ループに再設計** (v0.5.2 の固定ポーリングを置き換え):
    - `while qm.food() < 8` で**満腹になるまで連続して食べる**。各パン後に `food X -> Y` を表示
    - **パンがない間は `wait_ticks(40)` でパン入手を待機** (マクロは生存維持) → パンを見つけたら即食べる。
     これで「条件 true のまま終了 → 再トリガーされない」デッドロックを回避 (level-triggered 再起動ではなく
      スクリプト側待機を採用 — エンジンの start セマンティクス (エッジ trigger) は維持)
    - `use_item` 失敗は連続 3 回で "use_item keeps failing, stopping" にて終了
  - 単体テストは変更なし (パッシブは fake API で登録/解除のみ検証、grace は実機依存)。
- [x] **2026-12-14**: **v0.5.2** — `qm.use_item` の食べ完了修正 + パッシブ自動停止の可視化 + 待機中バッジ。
  - **#6「equip → use_item 後にインベントリが変わらない」の根本原因と修正**:
    - 原因: `Minecraft.handleKeybinds` は毎ティック「**アイテム使用中 かつ 使用キー (keyUse) が物理押されていない**」を検知すると `MultiPlayerGameMode.releaseUsingItem` を呼び **RELEASE_USE_ITEM パケットを送る**。マクロがプログラム的に `useItem` を開始するとクライアント側は `startUsingItem` (予測 CONSUME → `qm.use_item` は true) になるが、使用キーが物理押されていないため**次のティックでサーバー側で使用がキャンセルされ、食べ切り (server 側 32 tick) が完了しなかった**
    - 修正: `MacroUseHold` + `MultiPlayerGameModeMixin` を追加。`qm.use_item` が Success を返した間だけ Mixin が `releaseUsingItem` をキャンセル (RELEASE パケット送信を抑制)。ホールドは「プレイヤーがアイテム使用でなくなった」毎ティックチェック (`KeybindManager.onClientTick` → `MacroUseHold.update`) と 300 tick 上限 (stuck 安全ネット) で自動解除
    - 使用キーの `isDown` を直接立てる方式は `handleKeybinds` の「isDown && !isUsingItem → startUseItem」連打パスが暴発するため採用せず、`releaseUsingItem` の呼出のみを抑制する Mixin 方式を採用
  - **#13「ハング」の原因特定と修正**: パッシブ条件の true→false エッジで実行中マクロを停止する際、
    何も通知しないため `wait_ticks` 中に食べ完了 → 条件反転 → **無言で kill** され「ハング」に見えていた →
    - 自動停止時に `[QuickMenu]` へ `passive_stop` メッセージ (「マクロ「%s」のパッシブ条件が解除されたため、実行中のマクロを停止しました」) を送信するよう修正 (4 言語)
    - テスト #13 を固定 `wait_ticks(40)` から**空腹度ポーリング** (2 tick 間隔 × 最大 20 回) に再構成。食べ切りで条件が反転して自動停止されるのは正常挙動であることを確認ポイントに明記
  - **パッシブ待機中バッジ**: ラジアルボタン右下の実行中バッジ (緑 ▶) と同じ位置に、アーム中 (条件登録済み・未実行) のバッジを**琥珀色 ◐** で追加。実行中なら ▶ が優先表示
- [x] **2026-12-14**: **v0.5.1** — 実機テストで判明したインベントリ操作 / 食事 API の問題修正。
  - **`qm.move_item` がアイテムをカーソルに置いたままになる問題**: 移動元スロットが空の場合、1 回目の PICKUP が何も拾わず、2 回目の PICKUP が**移動先スロットのアイテムをカーソルに拾ってしまう**バグ →
    - 移動元が空なら false を返して何もしない
    - カーソルにアイテムがある場合 (PICKUP が入れ替えになる) も false を返す
    - 1 回目クリック後に `menu.carried` を確認し、確実に拾えてから 2 回目クリックを送る
  - **`qm.equip` + `qm.use_item` で食べられない問題**: `equip` がストレージ内 (9-35) のアイテムのスロット番号を返し、`select_slot` が 0-8 に clamp するため**間違ったホットバーのスロットが選択され、使用出来なかった** →
    - `equip` を改善: ストレージ内の場合は**空のホットバー スロットへ自動移動** (move_item) してから選択し、ホットバーのスロット番号を返す。ホットバーが埋まっている場合のみストレージのスロット番号を返す (呼び出し側は `slot >= 9` で判定可能)
    - `use_item` の戻り値を改善: 常に true だったのを、クライアント側の使用判定結果 (`InteractionResult.Success` のみ true) に変更。満腹 (FAIL) / クールダウン (PASS) 中は false を返すため、マクロ側で失敗を検出してリトライできる
  - **`qm.pickup_slot`**: スロットもカーソルも空なら false を返す (何もしない)
  - **26.x のインベントリ同期方式の調査結果** (参考):
    - `handleContainerInput` は「ローカルクリック (`menu.clicked`) → 変更済みスロットの差分 + カーソル状態をパケットで送信」方式。サーバー側 `handleContainerClick` はクリックを適用した後、クライアント報告の `changedSlots` / `carriedItem` でサーバー状態を上書きし `broadcastChanges()` する
    - ホットバー選択のサーバー同期は `MultiPlayerGameMode.ensureHasSentCarriedItem()` が担当 (`ServerboundSetCarriedItemPacket` 送信)。毎ティックの `tick()` と `useItem` / `attack` 等のアクション時に呼ばれるため、`select_slot` 後は自動で同期される
    - 食事のサーバー側ロジック: `handleUseItem` → `ServerPlayerGameMode.useItem` → `ItemStack.use` → `Consumable.startConsuming` → `canConsume` (`Player.canEat` = 無敵 or 常時食べ可能 or `needsFood()`) → `startUsingItem` (食べ切りはサーバー側で約 32 tick 後に完了)
  - テストスクリプト更新: #6 (use_item の結果判定 + 食べ切り待ち) / #13 (リトライ付きループ) / #14 (自己設定型: ストレージの非空スロット → 空のホットバー へ移動 + pickup_slot デモ)
- [x] **2026-12-14**: **v0.5** — パッシブ条件マクロ + インベントリ制御 + 実行時間制限の無制限化 + バグ修正 3 件。
  - **バグ修正**:
    - 緊急停止キー (K) クラッシュ: `emergencyStop()` / `clear()` の `entries.forEach { removeEntry(it) }` が forEach 中に `entries` を変更し ConcurrentModificationException → `toList()` スナップショットで修正
    - `qm.equip` が常に -1: 26.4 の `Registry.get(Identifier)` が `Optional<Holder.Reference<T>>` を返すのに対し旧バージョンは `Item` を直接返す型不一致 → `item_count` と同じ `itemMatches` (文字列照合) に統一
    - アクション編集画面の Done/Cancel ボタン消滅: スクロール対応で追加したパネル scissor クリップがパネル外 (フッター) のボタンを隠していた → 2 パス描画 (1 パス目: パネル内クリップでコンテンツのみ、2 パス目: フッタークリップで Done/Cancel のみ、widget の `visible` フラグで切り替え)
  - **実行時間制限**: `macroMaxRunSeconds` のデフォルトを 10 → **0 (無制限)** に変更。0 = 無制限 (K で随時停止可能)。設定 UI の min も 0 に。
  - **パッシブ条件 (`qm.passive(fn)`)**: マクロスキプト内で条件関数を登録するとアーム状態になり、`MacroExecutor.advancePassives()` が毎ティック評価。条件 false→true かつ未実行なら自動開始、true→false かつ実行中なら自動停止 (アームは維持)。
    - 自動停止は**猶予方式** (v0.5.3): 条件 false で即 kill せず 4 tick 猶予 (`PASSIVE_STOP_GRACE_TICKS`) を設定。猶予内にマクロが自然終了すれば clean (通知なし)、「満腹になるまで食べる」等の完了表示が流れなくなる。猶予超過でまだ実行中 (無限ループ等) なら強制停止 + `passive_stop` 通知 (v0.5.2 の無言停止が「ハング」に見えていた問題への対策もここ)
    - アーム中のボタンには琥珀色 ◐ バッジ、実行中は緑 ▶ バッジを右下に表示 (v0.5.2。実行中が優先)
    - 解除: `qm.passive(nil)` / ボタン再押下 (トグル) / `qm.stop` / 緊急停止 K (全解除) / ボタン削除
    - 条件関数の評価にも `InstructionLimiter` が効くことを luaj の debug hook 動作で確認済み (直接 `fn.call()` でも発火)。エラー時は自動解除 + チャット報告 (無限エラーループ防止)
    - 再登録時は前回評価結果を引き継ぎ、パッシブ起動による再実行で偽のエッジ (false→true) を作らない
    - 条件関数は検知のみ想定 (`currentEntry` 未設定のためアクション不可)。上限 32 条件 (`MAX_PASSIVES`)
  - **インベントリ制御**: `qm.move_item(from, to)` (PICKUP 2 回 = 拾う→置く、移動先が埋っていれば入れ替え) / `qm.pickup_slot(slot)` / `qm.get_cursor()` (`player.containerMenu.carried`、サーバー同期済み) / `qm.set_cursor(id, count?)` (クライアント側のみ、サーバー不反映を明記)
    - スロット mapping: プレイヤーインベントリ 0-8 (ホットバー) → InventoryMenu スロット 36-44 (`USE_ROW_SLOT_START`)、9-35 (メイン) → 同番号
    - `handleContainerInput(CONTAINER_ID=0, ...)` は容器画面を開いているとサーバー側 containerMenu が別ものになるため `hasContainerOpen()` でガード
    - バージョン差異: 26.x は `handleContainerInput` + `ContainerInput.PICKUP`、1.21.11 は `handleInventoryMouseClick` + `ClickType.PICKUP` → stonecutter 置換で吸収
    - `qm.set_cursor` のアイテム解決はレジストリキー照合 (`resolveItem`) でバージョン非依存に
  - 単体テスト追加: move_item / pickup_slot / get_cursor / set_cursor / passive 登録・解除 (計 36 件 + ActionKeybindTest 4 件)。
- [x] **2026-12-13**: **API 大拡張 (v0.4)** — 「万能マクロ」を狙った検知・操作・ユーティリティの追加。
  - プレイヤー操作: `qm.use_item` / `qm.attack` / `qm.select_slot` / `qm.equip` / `qm.drop` / `qm.jump` / `qm.set_sneak` / `qm.set_sprint` / `qm.set_fly` / `qm.look_at` / `qm.yaw` / `qm.pitch` / `qm.rotation`
  - 検知: `qm.entities` / `qm.nearest_entity` / `qm.target_entity` / `qm.find_entity` / `qm.players` (エンティティレーダー: id・名前・体力・座標・距離) / `qm.target_block` / `qm.block_below` / `qm.find_blocks` (読み込み済みチャンク内の鉱石レーダー) / `qm.get_inventory`
  - 環境: `qm.time` / `qm.is_day` / `qm.is_raining` / `qm.is_thundering` / `qm.biome` / `qm.light`
  - プレイヤー情報: `qm.max_health` / `qm.velocity` / `qm.speed` / `qm.on_ground` / `qm.time_since_hurt` (被弾検出は `PlayerTracker` が毎ティック体力減少を検知)
  - チャット: `NetworkCaptureMixin` で `ClientPacketListener` の chat ハンドラ (player/system/disguised) を傍受し `ChatCapture` のリングバッファ (64 件) に保存。`qm.chat_count` / `qm.chat_at` / `qm.last_chat` / `qm.wait_chat(pattern, timeout?)` (一致まで yield 待機)
  - ユーティリティ: `qm.notify` / `qm.ping` (pong パケットから latency 算出) / `qm.tick_count` / `qm.time_ms` / `qm.json_encode` / `qm.json_decode` (Gson ベースの `JsonConverter`) / `qm.storage` (再起動またぎの永続 KV、`MacroStorage`)
  - 設計: `LuaApi` の新メソッドはすべてデフォルト実装付きのため、既存のテスト fake (`RecordingApi`) は無変更で動作。MC 依存は `ClientLuaApi` のみ。
  - バージョン差異は stonecutter 置換で吸収 (26.4 の `getBiome(x,y,z)`、1.21.11 の `getDayTime` / `displayClientMessage`)。chat ハンドラ名は全バージョン一致を確認済み。
  - 単体テスト追加: wait_chat (一致/タイムアウト/不一致スキップ)・JSON encode/decode・storage・検知系デフォルト値 (計 30 件)。
- [x] **2026-12-01 (3)**: マクロ言語を **Lua に完全移行**。
  - 自作の行ベース言語 (MacroParser / MacroInterpreter) を廃止し、`MacroActionData.script` を Lua ソースとして実行。
  - `org.luaj:luaj-jse:3.0.1` を `include` で jar にバンドル (約 1MB、純 Java のため stonecutter 全バージョン共通)。
  - サンドボックス: `io` / `os` / `require` / `loadfile` / `dofile` を削除し、ファイル・OS アクセスを禁止。ゲームへのアクセスは `qm` テーブル経由のみ。
  - `print` はローカルチャット ([QuickMenu] プレフィックス) にリダイレクト。
  - `wait` は Lua コルーチン (`LuaThread.resume`) で実現。`qm.wait(秒)` / `qm.wait_ticks(t)` / `qm.exit()` が yield する。
  - 無限ループ対策: `globals.debuglib` に命令数カウンタ (`InstructionLimiter`) を仕込み、1 スライス (resume 1 回) あたり `macroMaxStepsPerTick` 命令を超えたらエラーで強制停止。ゲームはフリーズしない。
  - エラーは行番号付きでチャット + エディタに表示 (`quickmenu.macro.error.line` / `plain`)。
  - `MacroCompiler.checkSyntax` によるエディタのリアルタイム構文チェック。
  - 単体テスト (`LuaMacroTest`, 19 件): コルーチン制御・サンドボックス・命令数上限・エラー行番号など。Minecraft に依存しない設計 (`LuaApi` を差し替え)。
- [x] **2026-12-01 (2)**: マクロ言語 v3.1 — 便利機能セット (廃止された自作言語の最終版)。
- [x] **2026-12-01**: マクロエンジン v3 大改修 (廃止された自作言語の基盤)。
- [x] **2026-08-07**: `SleepActionData` / キーアクション tap/press/release モード等の先行実装。

---

## 1. 目的

ボタン1つ(またはキーバインド)で、複数コマンド・キー押下・待機・分岐・ループを組み合わせた処理を実行できるマクロ機能。

「待機を挟んだ処理」「条件分岐」「繰り返し」に加え、**関数・文字列処理・テーブル**が使える本格的なスクリプト実行環境を、
ゼロから言語を設計せず Lua を埋め込むことで低コストに実現する。

---

## 2. 実行モデル(ティック駆動 + コルーチン)

- `MacroExecutor` (シングルトン) が全クライアントティックで各インスタンスを **1 スライス** (Lua コルーチンの resume 1 回) 前進させる。
- スクリプトは `LuaThread` (コルーチン) 上で動作:
  - `qm.wait` / `qm.wait_ticks` / `qm.exit` が `coroutine.yield` する
  - 呼び出し側は yield 値を見て `waitRemaining` (ティック) を設定し、経過後に resume する
  - ユーザー自身の `coroutine.yield` も許可 (値が数値ならティック待機とみなす)
- 実行は**トグル式**: 同じボタンで開始/停止。`MacroExecutor.toggle(owner, action)`。
- ティックフック: `logic/KeybindManager.kt` の `onClientTick` → `MacroExecutor.advanceAll()`。

### 安全対策

| 対策 | 内容 |
|---|---|
| 命令数上限 | 1 スライスあたり `macroMaxStepsPerTick` (デフォルト 100,000) 命令を超えるとエラーで停止。`while true do end` でもゲームはフリーズしない |
| 最大実行時間 | `macroMaxRunSeconds` (デフォルト 0 = 無制限、v0.5 で変更)。有限の値を設定すると超過時に強制停止 + チャット警告 |
| 緊急停止 | 専用キーバインドで全インスタンス破棄 + パッシブ条件全解除 (`emergencyStop`) |
| チャットクールダウン | `chatCooldownSeconds` (デフォルト 1 秒)。クールダウン中の `qm.chat` は yield で待ってから送信 |
| エラー隔離 | エラーはチャットに1行表示して当該インスタンスのみ停止。クラッシュしない |
| パッシブ条件の安全 | 条件関数も `InstructionLimiter` で保護 (上限 32 条件)。エラー時は自動解除 + 報告 |

---

## 3. Lua API (`qm` テーブル)

```lua
-- 例: 体力が半分以下なら回復コマンド
if qm.health() < 10 then
  qm.cmd("/heal")
  qm.print("回復しました")
end

-- 例: ネザーにいる間 5 秒ごとに座標を送信
while true do
  if qm.dimension() == "minecraft:the_nether" then
    qm.cmd("tellraw @a {\"text\":\"" .. qm.pos() .. "\"}")
  end
  qm.wait(5)
end
```

| 関数 | 戻り値 | 説明 |
|---|---|---|
| `qm.cmd(コマンド)` | — | コマンド実行 (先頭 `/` は省略可) |
| `qm.chat(テキスト)` | — | チャット送信 (256 字切捨て、クールダウン設定あり) |
| `qm.key(keybind名)` | — | ゲーム内キーバインド押下 |
| `qm.print(テキスト)` | — | ローカルに [QuickMenu] メッセージを表示 |
| `qm.wait(秒)` | — | 待機 (小数可。0.05 = 1 ティック) |
| `qm.wait_ticks(ティック)` | — | 待機 (ティック精度) |
| `qm.exit()` | — | マクロ即終了 |
| `qm.run(マクロ名, 引数...)` | bool | 別マクロを新規インスタンスとして開始。引数は `args` グローバル (`args[1]`…) で参照 |
| `qm.stop(名前)` / `qm.stop()` | — | 指定マクロ / 全マacroを停止 |
| `qm.running(名前)` | bool | 指定マクロが実行中か |
| `qm.health()` / `qm.food()` / `qm.xp()` | 数値 | 体力 / 空腹度 / 経験値レベル |
| `qm.x()` / `qm.y()` / `qm.z()` / `qm.pos()` | 数値/文字列 | 座標 |
| `qm.dimension()` | 文字列 | 現在の次元 (`minecraft:overworld` 等) |
| `qm.held_item()` | 文字列 | メインハンドのアイテム ID |
| `qm.item_count(ID)` | 数値 | 手持ち + オフハンドの合計個数 |
| `qm.key_down(keybind名)` | bool | キーが押されているか |
| `args` (グローバル) | テーブル | `qm.run` で渡された引数 |
| `qm.move_item(移動元, 移動先)` | bool | インベントリスロット (0-8 ホットバー / 9-35 メイン) の移動・入れ替え。移動元が空 / カーソルにアイテムがある / 容器画面を開いている間は false |
| `qm.pickup_slot(スロット)` | bool | スロットのスタックをカーソルに拾う (空スロットへの PICKUP はカーソルを置く操作。何もしない場合は false) |
| `qm.get_cursor()` | テーブル/nil | カーソル上の `{id, count}` (サーバー同期済み) |
| `qm.set_cursor(ID, 個数?)` | bool | カーソル設定 — **クライアント側のみ**、サーバーには反映されない |
| `qm.passive(fn)` / `qm.passive(nil)` | — | パッシブ条件のアーム / 解除。条件 true で自動開始・false で自動停止 |
| `qm.use_item()` | bool | 右クリック使用。**成功 (Success) のみ true** — 満腹 / クールダウン中は false |
| `qm.equip(ID)` | int | アイテムを探して選択。ストレージ内 (9-35) の場合は空のホットバーへ自動移動してから選択し、ホットバーのスロット番号を返す (移動不可ならストレージのスロット番号、無ければ -1) |

> v0.4 の検知・操作 API 一式 (`qm.entities` / `qm.wait_chat` / `qm.storage` 等) は冒頭の「実装状況」 changelog を参照。

標準の Lua ライブラリ (math / string / table / coroutine / pcall / 独自関数定義) がすべて使用可能。

---

## 4. サンドボックス

- `LuaSandbox.createGlobals` が実行環境を構築:
  - ロードするライブラリ: BaseLib / TableLib / (Jse)StringLib / (Jse)MathLib / CoroutineLib
  - **ロードしない**: PackageLib / IoLib / OsLib → `require` / `io` / `os` は存在しない
  - さらに `loadfile` / `dofile` を nil 化
  - `print` を QuickMenu のローカルメッセージに差し替え
- Lua から JVM クラスには直接アクセス不可 (Java ブリッジは `qm` のみ)。
- 配布マクロに危険なコードが書かれていても、ゲーム内操作の範囲に閉じ込められる。

---

## 5. データ直列化

- `MacroActionData` (type `"macro"`) の `script` フィールドに Lua ソースをそのまま保存。形式変更なし。
- トグル実行状態は永続化しない。
- インポート/エクスポート (Base64) はテキストのまま通る。

---

## 6. エディタ

- `TextMacroEditorUI`: リアルタイム構文チェック (`MacroCompiler.checkSyntax`) + エラー表示 (行番号付き) + ▶ Run でテスト実行。
- シンタックスハイライト・行番号表示は将来課題 (MultiLineEditBox の描画差し替えが必要)。
- ブロックエディタ案 (旧 §6): Lua AST ではなく**スニペット挿入方式**に再定義するのが現実的。
  「コマンドを実行」「待つ」等のブロック → 対応する Lua コード片をテキストに挿入する。

---

## 7. 実装ファイル対応表

| ファイル | 内容 |
|---|---|
| `macros/lua/LuaApi.kt` | Lua から呼べる機能のインターフェース (MC 非依存) |
| `macros/lua/LuaSandbox.kt` | Globals 構築 + サンドボックス + qm テーブル + 命令数上限 |
| `macros/lua/LuaMacroInstance.kt` | コルーチン駆動の 1 インスタンス (step / wait / error) |
| `macros/lua/MacroCompiler.kt` | コンパイル・構文チェック・プレビュー・エラー変換 |
| `macros/ClientLuaApi.kt` | Minecraft 実装 (コマンド/チャット/キー/座標/インベントリ) |
| `macros/MacroExecutor.kt` | インスタンス管理 + ティック前進 + qm.run/stop + 緊急停止 |
| `macros/MacroRegistry.kt` | 名前 → マクロの解決 (フォルダの子も含む) |
| `macros/MacroError.kt` | エラー (行番号 + メッセージ) |
| `ui/TextMacroEditorUI.kt` | テキストエディタ (エラー表示・▶ Run) |
| `src/test/.../LuaMacroTest.kt` | 単体テスト (RecordingApi で MC 非依存) |
