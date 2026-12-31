# Phase 4　配列定義・描画・入力の検証

[編集方法](layout.md) と [実験用の差分](https://github.com/soramimi/mimizc-android/blob/5a7e5ef/docs/layout-example.patch) を追加した。標準版は引き続き日本語、英数字、記号 1、記号 2 の各 4 行で、数字列とカーソルキーの常設は Phase 5 で検討する。

## 変更の範囲

- `app/src/main/assets/layouts/` の 4 ファイルを編集元とした。生成スクリプトを削除し、各面は IME サービス内で初回に読み込み、検証に成功したものだけを再利用する。
- キーを `id`、`label`、`action` と任意の寸法・外観・リピート設定に整理した。以前の `center` を廃止し、サービスに渡す値を `KeyAction` に統一。Shift は View 側で処理し、初回とリピートは同じ送出処理を使う。
- キー配置を Android に依存しない `KeyPlacement.kt` に移した。View の大きさ、配列、テーマが変わったときに矩形を更新し、描画と押下の両方で同じ一覧を使う。移動中は押下キーを保持し、次の指で面が切り替われば新しい面で再判定する。
- 基準コミット `0b2acce` の JSON と標準版を比較した。新しい ID を除外し、旧 center を展開して、省略時の幅 1 と小数の表記差を正規化すると、4 面全 136 キーの順序・表示・動作・相対寸法・リピート設定は一致した。

## 編集実験

1. 英数面に記号 1 の数字列を追加。Enter を 2.0 から 1.6、Space を 3.4 から 2.2 にし、Space の両側に各 0.8 の左右カーソルを配置。英数面は 4 行 34 キーから 5 行 46 キーになった。他の面と Kotlin を変えずに `make debug test` でビルドし、全 5 APK の配列を照合した。
2. 初回は JSON だけの変更を Gradle が検出せず、テストが UP-TO-DATE になった。`app/build.gradle.kts` で配列ディレクトリを JVM テストの入力に登録し、実験版で `make test` を再実行した。
3. 英数面の最下段だけを再編集し、左キーをカンマの左、右キーをピリオドの右に移動した。JSON だけの変更で `:app:testDebugUnitTest` が再実行され、全テストが通った。標準版に戻して `make check` を実行した。

## 標準版の検証結果

クラウドの Linux x86_64、JDK 21、Android SDK 35 を使用。直前の更新で `scripts/build_mozc.sh` の NDK リンク処理が変更されたため、Phase 1 の成果物とバイト単位で一致することを確認してから、同じ `mozc.data` と 4 ABI の `libmozc.so` を再配置した。辞書は既存のものを使用し、ネイティブの再コンパイルは行っていない。

| 検査 | 結果 |
|---|---|
| `make check` | 終了コード 0。assembleDebug、testDebugUnitTest、lintDebug が成功 |
| JVM テスト | app 57 件、mozc 10 件。失敗、エラー、スキップは各 0 件。標準版に戻した際も app のテストは再実行、mozc は前回の結果を再利用 |
| lint | エラー 0 件。警告は RedundantLabel、DataExtractionRules、ClickableViewAccessibility、ApplySharedPref が各 1 件。情報は AutoboxingStateCreation が 2 件 |
| APK | Universal、arm64-v8a、armeabi-v7a、x86、x86_64 の全 5 ファイルで署名と ZIP CRC を検証。4 面の JSON、mozc.data、対象 ABI の libmozc.so はビルド入力と一致 |

追加した 7 テストでは、ID の重複・欠落、空ラベル、不正なアクション、寸法、Shift 時の表示と入力、矩形の境界、余白、移動したキーの動作を確認した。全キーの中心で元のキーを取得でき、正の面積があり画面外配置・重なりがないことを 1080×672、1920×360、1600×800、241×187 px の各領域で検査した。

| Universal debug APK | 英数面 | SHA-256 |
|---|---|---|
| 標準版 | 4 行 34 キー | `17aceb695820961be07942ad3372e9b62e5ab6327018e2cbf2abe69ec73416f8` |
| 編集例 | 5 行 46 キー | `d069309e054ac8ec3b38aa07371a79f8638ee2a5db322000d67ae1c116f8136d` |

## 未検証

`adb devices` に接続端末がなく、`/dev/kvm` もないため実機・エミュレーターでは未検証。特に 4 行と 5 行の切替時の高さ、文字の収まり、2 本指での連続入力、リピートの実時間、変換中の左右移動、編集先ごとの方向キー対応、候補選択と読み上げは端末で確認する。JVM の矩形テストは Android の描画や IME の動作を直接実行しない。
