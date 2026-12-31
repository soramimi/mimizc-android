# Phase 2　mimizc の QWERTY 専用化

[Phase 1](phase1.md) で検証した Zinna-IME 0.1.3（3ae2cb2177a9ebc6661e674de5930ff522b632da）の追跡ファイルを取り込んだ。暫定の表示名は mimizc、debug 版は `io.github.soramimi.mimizc.debug`。上流版と区別するためアイコンも変更した。Kotlin の名前空間と Mozc の JNI クラス名は維持した。上流の LICENSE と NOTICE は原文のまま保持し、[配布前の確認事項](build.md#ライセンスと配布前の確認) は引き続き未解決。

## 入力経路の変更

- ZinnaImeService は入力 View 作成時に qwerty_kana、読み込み失敗時には qwerty_ascii を試す。切替は従来通り、次の面の読み込みに成功した後で合成中の文字列を submit し、View と Mozc を更新する。読めなければ現在の面を維持する。
- QwertyPlane が許可する ID は下表の 4 つだけ。LayoutRepository は配列を APK の assets から直接読み、ID、入力方式、行とキーの有無、方向出力の有無、切替先を検査する。初期値や復元された keyboard_style、filesDir/layouts は参照しない。テーマやユーザー辞書の復元機能は維持した。
- SettingsActivity から入力方式選択とフリックガイドの設定を除去。旧方式を選ぶ KeyboardStyle と関連する設定の読み書きを廃止した。システムの IME 選択ボタンは維持している。
- MozcSession は生成済み Protocol Buffers の列挙値を使用する。英数面と記号面は同じ入力方式。数字と記号は InsertSymbol によって直接挿入する。既存の QWERTY 配列 JSON は変更していない。

| 面 | 切替先 | SpecialRomanjiTable / CompositionMode |
|---|---|---|
| qwerty_kana | 英数 | QWERTY_MOBILE_TO_HIRAGANA / HIRAGANA |
| qwerty_ascii | かな、記号 1 | QWERTY_MOBILE_TO_HALFWIDTHASCII / HALF_ASCII |
| qwerty_symbol | 英数、記号 2 | 同上 |
| qwerty_symbol2 | 英数、記号 1 | 同上 |

フリック 4 面のファイルやガイド描画コードは Phase 3 の整理対象として残した。通常の入力経路では選べない。FlickKeyboardView のキー配置とタッチ処理は引き続き共用し、Shift の状態遷移だけを JVM で検査可能な ShiftState に分離した。

## 再ビルド

作業場所は mimizc-android ルート。[ツール構成](build.md) は Phase 1 と同じ。クラウドでは Bash で `source /workspace/ime-tools/activate` を実行する。新規チェックアウトでは先に以下を実行する。build_mozc.sh が固定 SHA の Mozc を取得する。既存の third_party/mozc があれば事前に HEAD が `3f235b4eb6fcff7d14ef5f0fb8ee56de7ee4c732` であることを確認する。

```bash
set -eo pipefail
./scripts/fetch_dictionaries.sh
./scripts/build_mozc.sh
```

今回は Phase 1 の 5 APK の SHA-256・署名・内容を再検査し、同じネイティブ成果物を再利用した。mozc、patches、scripts に上流との差分はない。以下の生成物は Git 管理外なので、再利用する場合も Gradle 実行前に存在を確認する。

```bash
set -eo pipefail
test -s mozc/src/main/assets/mozc.data
for abi in arm64-v8a armeabi-v7a x86_64 x86; do
  test -s "mozc/src/main/jniLibs/$abi/libmozc.so"
done
gradle --offline --max-workers=4 --no-configuration-cache :app:assembleDebug \
  :app:testDebugUnitTest --rerun :mozc:testDebugUnitTest --rerun lintDebug
```

依存キャッシュのない初回は --offline を外す。Gradle 8.11.1 が PATH にない場合は ./gradlew を使う。上流の配列再生成は不要。

## 実行結果

Gradle は終了コード 0（2 分 5 秒）。両モジュールの testDebugUnitTest を再実行した。各 build/test-results/testDebugUnitTest/TEST-*.xml 計 11 件と build/reports/lint-results-debug.xml を集計した。

| 対象 | JVM 合格 | 失敗・エラー・スキップ | lint エラー | 警告 | 情報 |
|---|---:|---:|---:|---:|---:|
| app | 62 | 0 | 0 | 16 | 2 |
| mozc | 9 | 0 | 0 | 1 | 0 |
| 合計 | 71 | 0 | 0 | 17 | 2 |

- Phase 1 の 68 件から旧方式選択用の KeyboardStyleTest 6 件を外し、QwertyPlaneTest 5 件と QwertyInputTest 4 件を追加した。既存の候補順・読み、Enter、Backspace、配列、フリック判定、バックアップ等のテストも実行した。
- 実際の同梱 JSON を使い、4 面の遷移先、両記号面からの復帰、未知 ID・壊れたデータの拒否、日英の変換表とモード、英字 26 文字、数字 10 文字、記号直接挿入、削除と Enter のリピート指定、方向を伴う指移動、Shift の一回・ロック・解除を検査した。テストはキーの出力と設定値までを対象とする。
- app の警告は UnusedResources 13 件、RedundantLabel、DataExtractionRules、ClickableViewAccessibility が各 1 件。上流版比で未使用の旧アイコン関連が 4 件増加した。情報は AutoboxingStateCreation 2 件。mozc の警告は ApplySharedPref 1 件。Phase 1 と同様にライブラリのシンボル除去と計測設定の書き込みにも警告が出た。
- 全 APK で apksigner verify、ZIP の CRC、対象 ABI の libmozc.so、mozc.data、同梱配列 8 ファイルの原本との一致を確認。Universal 版の aapt2 出力で minSdk 24、targetSdk 35、IME サービスと BIND_INPUT_METHOD、android.view.InputMethod を確認。INTERNET 権限の宣言なし。

出力先は `app/build/outputs/apk/debug/`。下記は今回の署名済み APK のハッシュ。

| ファイル | バイト | SHA-256 |
|---|---:|---|
| app-universal-debug.apk | 55,515,024 | `55684ecc60270c4aac8edca7e07af127f552f523d2f037cc06fb4c6abf427984` |
| app-x86_64-debug.apk | 42,187,254 | `ed28437289826f21356495ab06cd4a1e6d1b953df905066e37ad4b31396f2a47` |
| app-arm64-v8a-debug.apk | 42,319,668 | `8208d91f2f9ec1a7884f9027ab086ef1511b2a8fdef9af5ef3eaa2314a763f4f` |
| app-armeabi-v7a-debug.apk | 41,824,636 | `639ce093fe1d277bc40554ecbdbdf211db0ed1f4535df17d4226a6636851c13c` |
| app-x86-debug.apk | 42,339,704 | `a9e2358fdfa903a7aa0c32fa0605ae707ee2e8433cb5261019572e3209e2987a` |

## 未検証項目と端末での確認

ADB 接続端末と /dev/kvm がないため、実機での IME 有効化と操作は未検証。PLAN.md の Phase 2 のチェックは実装と自動テストの完了を表す。実機での完了条件を確認するまでは、フリック専用リソース等の削除は進めない。

1. テスト端末に `adb install -r app/build/outputs/apk/debug/app-universal-debug.apk` で導入する。元の IME を記録し、設定から mimizc を有効化・選択する。IME ID は `io.github.soramimi.mimizc.debug/io.github.soichi11208.zinna.ime.ZinnaImeService`。Phase 1 の上流版と取り違えないこと。
2. 初回と旧設定・配列を復元した後の双方で、かな面から開始し、12 キーに遷移しないことを確認する。英数 → ?123 → 第 2 記号面 → ABC → かなを往復し、設定画面に方式選択がないことも確認する。
3. `nihongo` →「日本語」の候補選択と確定、英数での `make -j8`、同一文字連打、Shift、削除長押し、合成中の切替、フォーカス移動を Phase 1 と比較する。終わったら元の IME に戻す。
4. JNI の実ロードとオフライン変換を確認する。特に Phase 1 のライブラリに記録された API 31 と minSdk 24 の差があるため、API 24〜30 での互換性は未確定。
