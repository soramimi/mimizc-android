# Phase 3　QWERTY 専用化後の整理

[Phase 2](phase2.md) の日本語ローマ字、英数字、記号 2 面の JSON は変更していない。入力時に使う配列は `app/src/main/assets/layouts/qwerty_*.json` の 4 ファイルに限定した。

## 変更点

| 対象 | 変更と維持した動作 |
|---|---|
| タッチと描画 | 共通 View を `QwertyKeyboardView` に改名。方向判定、しきい値、方向ガイド、プレビューを削除。押下位置のキーを使い、次の指が有効なキーに触れたときは先のキーを確定する。面が変わった場合は新しい面で当たり判定をやり直す。Shift、長押しリピート、キャンセルを維持。 |
| 配列 | フリック 4 面、方向別出力、濁点切替、4 面から使わないカーソル移動と IME 選択のキー定義を削除。`QwertyPlane.decode` は未知のフィールドや不正な遷移先を拒否する。数字・記号には引き続き `InsertSymbol` を使う。 |
| 読み込み・復元 | `LayoutRepository` は同梱配列を読む機能だけに限定。配列・テーマの保存、列挙、ユーザーファイルの読み込みを削除。新しいバックアップから両ディレクトリを外し、旧アーカイブの `files/layouts/` と `files/themes/` は復元時に無視する。既存ファイルの一括削除は行わない。 |
| 設定と外観 | 配列・テーマ一覧と未使用の文言を削除。Phase 2 で ic_mimizc に置き換えた旧アイコンとその生成スクリプトも削除。IME の有効化と選択、ユーザー辞書、学習データのバックアップ、試し入力、キー高さ、背景画像、ピュアブラックを維持。配色は Material You と旧 Android 向けの明暗 2 種を使う。 |
| 候補欄 | クリップボード履歴と、IME 非表示時も続く 250 ms 間隔の読み取りを削除。待機時は Undo を表示する。候補の横スクロールと選択処理を維持し、表示順を変えても元の候補 ID を Mozc に渡す。 |

## 生成物と Mozc の依存関係

- `scripts/gen_qwerty_layout.py` を一時ディレクトリで実行し、生成した 4 ファイルが同梱版と完全一致することを確認した。各面は 4 行で、キー数は日本語 33、英数字 34、記号 34 と 35。
- `scripts/gen_flick_layout.py` は配列 JSON の出力を廃止した。Mozc パッチ 0001 が参照する `patches/flick_geometry.inc` の生成機能だけを残した。[上流調査時](architecture.md) の Mozc の `flick-hiragana.tsv` から一時ディレクトリに再生成した 47 文字分の表は、追跡版と `cmp` で一致した。補正モデル自体の QWERTY 向け調整は行っていない。
- 同じ文字を続けて打つときの `endTogglingIfRepeat` は QWERTY でも実行されるため維持した。JNI、Mozc パッチ、辞書、上流の LICENSE と NOTICE は変更していない。

## 検証

[Makefile の手順](arch-linux.md) に従い、クラウドの Linux x86_64 環境で `make check` を実行した。辞書と 4 ABI のネイティブ成果物は既存のものを再利用した。

初回は APK 生成後、旧配列とテーマの復元を正常例としていた `ProfileBackupPathTest` の 2 件が失敗した。背景画像に置き換えて、ディレクトリ作成、名前中の連続したドット、親ディレクトリへの脱出拒否を引き続き検査する。別途 `BackupFilesTest` で配列・テーマの復元拒否と背景画像の復元を確認した。

| 対象 | 最終結果 |
|---|---|
| `:app:assembleDebug` | Universal と arm64-v8a、armeabi-v7a、x86、x86_64 の計 5 APK |
| `testDebugUnitTest` | app 50 件、mozc 10 件。失敗・エラー・スキップ各 0 件 |
| `lintDebug` | エラー 0 件、警告 4 件、情報 2 件。未使用リソースの警告は 0 件 |

警告は app の RedundantLabel、DataExtractionRules、ClickableViewAccessibility と mozc の ApplySharedPref が各 1 件。情報は app の AutoboxingStateCreation 2 件。

### 回帰確認の範囲

- `LayoutParseTest` と `QwertyPlaneTest` で 4 面のファイル集合、行幅、切替経路、Mozc モードを検査した。不正な JSON、方向フィールド、旧 ID、未知の遷移先は拒否される。
- `QwertyInputTest` で日英の a–z、Shift、数字・記号、Backspace、Enter を検査した。`KeyPress` に対して指が重なったときの確定順と旧ポインターの識別、削除キーを離したときの二重出力防止、両記号面でのキャンセルと連打を確認した。
- `CandidateOrderTest` で並べ替え後のフォーカスと、選択コマンド `SUBMIT_CANDIDATE` に元の ID が入ることを確認した。候補の描画やタップは JVM テストの範囲外。

### debug APK の検査

`app/build/outputs/apk/debug/` の全 5 APK に対して `apksigner verify` と ZIP の CRC 検査を実行した。各 APK の `assets/layouts/` は同梱 QWERTY 4 面と内容まで一致し、`assets/themes/` は存在しない。各 ABI の `libmozc.so` と `assets/mozc.data` もビルド入力とバイト単位で照合した。

Universal 版のパッケージは `io.github.soramimi.mimizc.debug`（0.1.3、versionCode 13、targetSdk 35）。DEX 内に `QwertyKeyboardView` があり、旧 View、FlickResolver、FlickDirection、ClipboardHistory、ColorAsStringSerializer のクラス記述子がないことを確認した。

| APK | バイト数 | SHA-256 |
|---|---:|---|
| app-universal-debug.apk | 55,930,586 | `2f7da59ce6ae4373a7d0bca64bd91b003bd86732457ca7ff83e2b0f630543bab` |
| app-armeabi-v7a-debug.apk | 42,240,198 | `05ab6d02621e7a48d8ded8ae3f2c7f4ba36f0d176770eef0da1de3eb82d4136a` |
| app-x86_64-debug.apk | 42,602,816 | `9553783a2714a5022ee4dad95aa3a416ca65a792175fadd286715d43962a3740` |
| app-arm64-v8a-debug.apk | 42,735,230 | `bba120f2073dbd30ad4c11eb9e0e90e4a3a1480c571becee5f0e7ec4ee6bd09b` |
| app-x86-debug.apk | 42,755,266 | `41d1bc39acfca50c2f75425c98bc990fa504bbdf0efb2fec1bac02f7d3ea8fd1` |

## 実機での確認が必要な項目

`adb devices` の接続先がなく、クラウド環境に `/dev/kvm` もないため、実機・エミュレーターでの操作は未検証。以下を端末で確認する。

1. IME を有効化し、日本語で「かな」を入力して候補を横スクロールし、選択・確定する。アプリを切り替え、未確定文字が持ち越されないことを確認する。
2. 英数で Shift の単発・ロック、同一文字の連打、両記号面の往復、未確定文字直後の記号挿入を試す。
3. 2 本指の連続入力、指を滑らせたときの出力、タッチキャンセル、長押し削除の開始と停止、画面回転を確認する。
4. 旧バックアップを復元し、配列とテーマが上書きされず、辞書・学習内容・背景画像が戻ることを確認する。

候補欄の複数行表示は Phase 2 時点から `expanded` を true にする呼び出しが見つからない。展開用の実装は維持し、操作の追加は行っていない。
