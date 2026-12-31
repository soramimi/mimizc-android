# Phase 0　Zinna-IME の構造と QWERTY 専用化の設計

現在の[配列の編集元](layout.md)は `app/src/main/assets/layouts/qwerty_*.json`。Phase 4 で生成スクリプトを廃止した。以下の上流調査で説明する生成手順は旧版のもの。

調査開始時の mimizc-android は `c832ec3810937cd5feb91ef10e758dbd44729765`。追跡ファイルは [PLAN.md](../PLAN.md) のみで、作業ツリーに変更はなかった。対象と上流のチェックアウト、作業ルートに適用される AGENTS.md は見つからなかった。以下は別途取得した上流の調査結果であり、調査後に取り込んだ実装との差分は [Phase 2 の記録](phase2.md) と [Phase 3 の記録](phase3.md) に示す。

| 対象 | 調査基準 |
|---|---|
| [Zinna-IME](https://github.com/soichi11208/Zinna-IME/tree/3ae2cb2177a9ebc6661e674de5930ff522b632da) | `3ae2cb2177a9ebc6661e674de5930ff522b632da`（調査時の main、0.1.3、versionCode 13） |
| [Mozc](https://github.com/google/mozc/tree/3f235b4eb6fcff7d14ef5f0fb8ee56de7ee4c732) | `3f235b4eb6fcff7d14ef5f0fb8ee56de7ee4c732`（上流の `scripts/build_mozc.sh` の MOZC_COMMIT） |

**設計方針**　上流の QWERTY 4 面と共通 View を使う。入口と遷移先を 4 面に制限してから、フリック専用機能を段階的に外す。先に [Phase 1 の無改造ビルド](build.md) で比較対象を確保する。

## 入力が確定するまで

以下のパスは Zinna-IME ルート基準。表の `A/` は `app/src/main/java/io/github/soichi11208/zinna/`、`M/` は `mozc/src/main/java/io/github/soichi11208/zinna/mozc/` を表す。

| 入口・責務 | ソースと処理 |
|---|---|
| Android 登録 | `app/src/main/AndroidManifest.xml` が `.ime.ZinnaImeService` を BIND_INPUT_METHOD、android.view.InputMethod で公開。`app/src/main/res/xml/method.xml` に ja_JP、keyboard、isAsciiCapable=false、SettingsActivity を指定。英数面は別 subtype ではない。 |
| 入力制御 | `A/ime/ZinnaImeService.kt` 自身が InputMethodService とコントローラーを兼ねる。onCreate で MozcSession を作り、onCreateInputView で配列、テーマ、候補欄、キーを組み立て、applyInputStyle を呼ぶ。 |
| 配列・表示 | `A/keyboard/LayoutRepository.kt` が JSON を `A/keyboard/KeyboardLayout.kt` の型に復号。`A/keyboard/KeyboardPanelView.kt` が背景と子 View を保持。`A/keyboard/FlickKeyboardView.kt` が両方式の描画・タッチ・Shift・リピートを担当。 |
| 編集 | onKeyOutput が KeyAction を振り分ける。`A/ime/EnterRouting.kt` は EditorInfo に応じた Enter の行き先、`A/ime/BackspaceRouting.kt` は選択範囲や合成中の削除を判断する。 |
| 変換 | `A/ime/MozcSession.kt` が要求・キー・セッションコマンドを組み立て、Output.toState で未確定列、確定結果、候補と ID を取り出す。byTier などの候補整列もここにある。 |
| 候補 | `A/keyboard/CandidateStripView.kt` の setCandidates が候補を表示。展開には `A/keyboard/FlowLayout.kt` を利用。待機中は操作・クリップボード欄にもなる。onCandidateSelected は ID が非負なら selectCandidate、負なら revert 後に文字列を直接確定する。 |
| JNI | `M/MozcEngine.kt` がセッションを同期制御し、evalLocked から `mozc/src/main/java/com/google/android/apps/inputmethod/libs/mozc/session/MozcJNI.java` の evalCommand へ直列化した Command を渡す。C++ 側は `third_party/mozc/src/android/jni/mozcjni.cc`。 |

1. computePlacement が行の weight、padStart、padEnd とキーの weight から矩形を作る。onDraw と onPointerDown は同じ placedKeys を使う。押下したキーを保持し、次の指が触れると先行タッチを確定する。通常は離指時に emit、repeatable は押下時から発火し、離指時に二重送信しない。
2. onPointerMove は `A/keyboard/FlickResolver.kt` で方向を選ぶ。未割当方向は CENTER へ戻る。QWERTY 全 136 キーには方向出力がない。Shift は View 内で OFF → ONCE → LOCKED → OFF と循環し、表示と送信文字を変える。ONCE は Input 後、Shift 全体は配列変更時に解除される。
3. Input は refreshClientContext、endTogglingIfRepeat、sendText を通る。印字可能な単一 ASCII は keyCode、それ以外は keyString。ローマ字合成は Mozc が担当する。InsertSymbol は handleSymbol で合成中なら submit し、文字列を直接 commitText する。
4. render は InputConnection のバッチ編集で commitText、setComposingText、finishComposingText を使い分け、カーソルと候補を更新する。応答が null なら recoverFromLostSession に入る。onStartInputView は設定変更時に View を再構築し、再開でなければ文脈をリセットする。onFinishInput で文脈・候補・合成を終了し、onDestroy で session.close を呼ぶ。

## 配列と遷移

`app/src/main/assets/layouts/<id>.json` の rows → keys → center → action がタップ動作。KeySpec.label は表示を上書きできる。例えば日本語面の「、」は Input の `,` を送る。編集元は `scripts/gen_qwerty_layout.py` の qwerty_kana、qwerty_ascii、qwerty_symbol、qwerty_symbol2。JSON だけを手修正すると再生成時に消える。

| ID | 各行のキー数 | InputStyle | 特徴 |
|---|---|---|---|
| qwerty_kana | 10 / 9 / 9 / 5 | QWERTY_HIRAGANA | 小文字、Undo、句読点。Shift なし。「空白」は convert で、合成中は SPACE、待機中は handleEnter に進む。 |
| qwerty_ascii | 10 / 9 / 9 / 6 | QWERTY_HALFWIDTH_ASCII | Shift、space、記号入口。 |
| qwerty_symbol | 10 / 10 / 9 / 5 | QWERTY_HALFWIDTH_ASCII | 数字・記号は symbol で直接挿入。 |
| qwerty_symbol2 | 10 / 9 / 9 / 7 | QWERTY_HALFWIDTH_ASCII | 追加記号。両記号面の ABC は英数へ戻る。 |

同梱 JSON の全 layout アクションを集計した。図の矢印は **resolve 適用前** の要求先を示す。

```mermaid
flowchart LR
  QK[qwerty_kana] -->|英数| QA[qwerty_ascii]
  QA -->|かな| QK
  QA -->|?123| QS[qwerty_symbol]
  QS -->|記号切替| QT[qwerty_symbol2]
  QT -->|?123| QS
  QS -->|ABC| QA
  QT -->|ABC| QA
  FK[flick_kana] -->|英数| FA[flick_ascii]
  FA -->|かな| FK
  FK -->|数字| FS[flick_symbol]
  FA -->|数字| FS
  FS -->|!?#| FT[flick_symbol2]
  FT -->|123| FS
  FS -->|かな| FK
  FS -->|英数| FA
  FT -->|かな| FK
  FT -->|英数| FA
```

`A/keyboard/KeyboardStyle.kt` の defaultLayoutId はかな面。resolve は両系統のかな・英数要求だけを下表に従って変換し、記号面と未知 ID はそのまま通す。MIXED では flick_kana → qwerty_ascii → flick_kana と往復し、どちらの記号系にも入れる。

| 保存値 | 初期面・かな要求 | 英数要求 |
|---|---|---|
| FLICK、未設定、不正値 | flick_kana | flick_ascii |
| QWERTY | qwerty_kana | qwerty_ascii |
| MIXED | flick_kana | qwerty_ascii |

switchLayout は解決先の読込失敗時に現在面を維持する。成功時は render(session.submit()) → lastTableKey 消去 → View の配列・ガイド更新 → applyInputStyle の順。スタイルが変わると SET_REQUEST、空白幅等の SET_CONFIG、SWITCH_COMPOSITION_MODE を送る。対応は Mozc の `src/protocol/commands.proto`、`src/composer/table.cc`、`src/data/preedit/` で確認した。

| 面 | SpecialRomanjiTable | CompositionMode | TSV・空白設定 |
|---|---|---|---|
| QWERTY かな | QWERTY_MOBILE_TO_HIRAGANA (20) | HIRAGANA (1) | qwerty_mobile-hiragana.tsv、全角 |
| QWERTY 英数・記号 | QWERTY_MOBILE_TO_HALFWIDTHASCII (22) | HALF_ASCII (3) | qwerty_mobile-halfwidthascii.tsv、半角 |
| フリックかな・英数・両記号 | 順に 13 / 17 / 42 | 順に 1 / 3 / 1 | 記号面は数字変換用に HIRAGANA、空白は半角 |

## 設定と復元経路

```mermaid
flowchart TD
  S[settings/SettingsActivity.kt] --> I[settings/ImeSettings.kt]
  I --> P[SharedPreferences ime_settings]
  P -->|keyboard_style| K[KeyboardStyle.of]
  P -->|revision 等| V[onStartInputView で再構築判定]
  K -->|defaultLayoutId / resolve| L[LayoutRepository.loadLayout]
  V --> C[onCreateInputView]
  C --> L
  L --> U[filesDir/layouts]
  U -->|ファイルなし・読取失敗| B[assets/layouts]
  R[ProfileBackup 復元] --> P
  R --> U
  R --> T[背景・テーマ・Mozc プロファイル]
```

- 設定画面は Compose。keyboard_style は enum 名で保存され、flick_guide_style、symbol_all_directions も revision 更新対象。View 初回読込失敗時の DEFAULT_LAYOUT_ID は flick_kana。上書きファイルが読めても JSON 解析に失敗すると null になり、同名 asset の再試行はない。
- SettingsActivity の BACKUP_EXTRAS に ime_settings、backgrounds、layouts、themes が含まれる。`M/ProfileBackup.kt` の復元は MozcEngine.load の applyStagedRestore で反映される。設定画面だけを消しても旧設定や同名 JSON が戻り得る。
- MozcEngine は libmozc.so を読み、assets/mozc.data を filesDir に展開し、更新時刻で再展開を判定。filesDir/mozc のプロファイル、`M/MozcProfileKey.kt`、onPostLoad、`M/UserDictionary.kt` の同期は維持する。個人辞書とビルド時の追加辞書は別経路。

## Phase 2・3 の変更境界

| 段階 | 変更候補と確認方法 |
|---|---|
| 2　入口固定 | KeyboardStyle.of、defaultLayoutId、resolve と LayoutRepository.DEFAULT_LAYOUT_ID を一緒に扱う。旧 FLICK・MIXED・不正値でも qwerty_kana で開始。SettingsActivity の方式選択を外す。4 面の ID と inputStyle を検査し、旧記号 ID や未知 ID を素通ししない。初期表示に失敗しても 12 キーへ戻さない。 |
| 2　復元・遷移 | 配列は同梱版を優先する経路に固定し、旧上書きで迂回できないようにする。テーマは分離。両記号面から ABC → 英数 → かなを確認。切替前の submit、英数 Shift、同一文字連打、候補 ID、削除リピートを回帰確認する。 |
| 3　専用部分 | flick_*.json、FlickGuideStyle.kt、FlickResolver.kt、方向ガイド・プレビュー、ModifyChar、guideStyleFor、専用設定を順に整理する。endTogglingIfRepeat は現在 QWERTY も通るため連打試験を先行。配列の保存・列挙・復元対象を整理し、他の設定や辞書を消さない。 |
| 3　共通部分 | FlickKeyboardView 本体、配置・描画・タッチ、Shift、キーリピート、KeyAction、候補欄、セッションを残す。gen_flick_layout.py は補正モデル用の patches/flick_geometry.inc も生成するため、0001 の依存を解消するまでは生成経路を保持する。 |

テストの起点は `app/src/test/java/io/github/soichi11208/zinna/keyboard/` の KeyboardStyleTest.kt、LayoutParseTest.kt、同階層の ime パッケージの候補・Enter・Backspace テスト。現在の LayoutParseTest は 7 面以上を要求するため、4 面へ削減する際に期待する ID 集合を更新する。専用化後は全遷移先の存在、4 面からの逸脱、保存値・復元後・壊れた JSON、記号面からの復帰を検査する。候補選択や別アプリへの未確定文字の持ち越しは端末で確認する。
