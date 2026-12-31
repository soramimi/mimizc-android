# Phase 1　Zinna-IME 0.1.3 無改造ベースライン

[ビルド手順](build.md) に従い、クラウド上の `/workspace/scratch/upstream` で実施した。比較対象は [Zinna-IME 3ae2cb2](https://github.com/soichi11208/Zinna-IME/tree/3ae2cb2177a9ebc6661e674de5930ff522b632da)、Mozc は [3f235b4](https://github.com/google/mozc/tree/3f235b4eb6fcff7d14ef5f0fb8ee56de7ee4c732)。両方とも開始時の作業ツリーはクリーン。ビルド後も Zinna-IME の git status に変更はなかった。上流に同梱された 8 面の JSON を使用し、配列の再生成は行っていない。

## 辞書とネイティブ入力

`./scripts/fetch_dictionaries.sh` が成功し、全 3 種の取得・件数チェックを通過した。次に Mozc の一時インデックスでパッチの順次適用を確認し、`./scripts/build_mozc.sh` で上流指定の 0001〜0007 を適用した。これらは Zinna-IME の標準ビルドに含まれる。以下はスクリプト出力の件数で、コメント行は含まない。

| 入力 | 取得・前処理後 | dictionary10.txt への採用 |
|---|---:|---:|
| dic-nico-intersection-pixiv | 102,214 | 102,213 |
| katakana-english | 24,621 | 24,064 |
| jawiki | 1,248,094 | 1,200,585 |
| 合計 | 1,374,929 | 1,326,862 |

生成した `third_party/mozc/src/data/dictionary_oss/dictionary10.txt` は 1,326,862 行。SHA-256 は `cc6f7437c968c8ceaa8c6ecf6e4144762f21688dbf3c273fd02139acfca1c627`。

## debug APK

**ビルド成功。** Bazel 9.0.2 で Android 向け package（約 36 分 36 秒）、ホスト向け mozc.data（約 2 分 58 秒）がともに成功。protocol/*.proto 全 9 ファイルは Mozc のパッチ適用後の原本と一致した。JDK 21.0.8、Gradle 8.11.1、SDK 35、NDK r29、CPU 4 コア相当、メモリ上限 32 GiB で実行した。

```bash
source /workspace/ime-tools/activate
cd /workspace/scratch/upstream
gradle --max-workers=4 --no-configuration-cache :app:assembleDebug
```

約 2 分で終了コード 0。出力先は上流の `app/build/outputs/apk/debug/`。以下は今回の debug 署名済みファイルの識別値。署名鍵などにより別環境では変わり得る。APK 自体は mimizc-android の管理対象に含めていない。

| APK | バイト | SHA-256 |
|---|---:|---|
| app-universal-debug.apk | 55,519,156 | `381409fa629d2f4694e0e6a6586a088fe32488264367c884b4a76f2e68fca973` |
| app-armeabi-v7a-debug.apk | 41,828,764 | `6e26a4b024da32a37299632a4b2f5296bf7bac7c5aaea16b1f05d1adc91f4327` |
| app-x86-debug.apk | 42,343,836 | `80960625b71f389252b7baa861287b3891e4e6b1cfe499bec392578baf6976a6` |
| app-x86_64-debug.apk | 42,191,382 | `40b4e1b8d00a04a8c745a7dacba1e1cdfce0586073ef07c89511782d6c189da2` |
| app-arm64-v8a-debug.apk | 42,323,796 | `643db911a4e162f95c896c872f52a95a3ef8305a2bfbf6781b55f9abf7b73e78` |

- output-metadata.json の 5 件すべてで apksigner verify と ZIP の CRC 検査に成功。各 APK の libmozc.so は対応 ABI の生成物とバイト単位で一致。Universal 版は arm64-v8a、armeabi-v7a、x86_64、x86 の全てを含む。8 面の JSON と assets/mozc.data も全 APK で原本と一致した。mozc.data の SHA-256 は `914cc41fc215225dc1e99e5adbbc1cd1393c49ba4ad2f5854acf57d9261b6da2`。
- Universal 版は APK Signature Scheme v2 で検証済み。aapt2 で `io.github.soichi11208.zinna.debug`、versionCode 13、minSdk 24、targetSdk 35、ZinnaImeService、BIND_INPUT_METHOD、android.view.InputMethod を確認。INTERNET 権限の宣言なし。
- ホスト側の辞書生成ツールは読み取り専用の `/home/agent/.mozc` 作成に失敗したが、Bazel はデータを書き出し正常終了した。Gradle も計測設定の書き込みに関する警告を出した。どちらも端末上のプロファイルの動作は未確認。
- stripDebugDebugSymbols は libmozc.so と libandroidx.graphics.path.so のシンボルを除去できず、そのまま格納した。リリース版のサイズや署名は検証対象外。
- 全 ABI の libmozc.so は file コマンドで Android 31 と表示された。APK が宣言する最小 API 24 との差があるため、API 24〜30 でのロード可否は実機で確認する。表示だけでは非互換とは断定できない。

## JVM テストと Android lint

初回はネイティブのコンパイルと並行して実施し、APK 生成後にも両モジュールの lint と単体テストを再実行した。いずれも終了コード 0 で、集計結果は同じだった。JVM テストは実機の JNI 初期化や変換動作を検証しない。

```bash
gradle --max-workers=4 --no-configuration-cache lintDebug
gradle --max-workers=4 --no-configuration-cache :app:testDebugUnitTest --rerun :mozc:testDebugUnitTest --rerun
```

| モジュール | 合格 | 失敗 / エラー / スキップ | lint エラー | 警告 | 情報 |
|---|---:|---:|---:|---:|---:|
| app | 59 | 0 / 0 / 0 | 0 | 12 | 2 |
| mozc | 9 | 0 / 0 / 0 | 0 | 1 | 0 |
| 合計 | 68 | 0 / 0 / 0 | 0 | 13 | 2 |

両テストタスクの実行をログで確認し、今回生成した各モジュールの `build/test-results/testDebugUnitTest/TEST-*.xml` 計 10 ファイルを集計。lint の集計元は各 `build/reports/lint-results-debug.xml`。上流の比較用に指摘は修正せず残した。

- app の警告は UnusedResources 9 件、AndroidManifest.xml の RedundantLabel と DataExtractionRules が各 1 件、FlickKeyboardView.kt:325 の ClickableViewAccessibility が 1 件。今後タッチ操作を変更する際は performClick への対応も確認する。
- app の情報は SettingsActivity.kt:340、444 の AutoboxingStateCreation。mozc の警告は ProfileBackup.kt:331 の ApplySharedPref。復元時の同期書き込みを変更する前に完了保証を確認する。

## 端末での未検証項目

`adb devices` の接続一覧は空。Android Emulator と /dev/kvm も利用できなかった。IME の登録・有効化、かな合成、英数と Shift、候補選択・確定、記号面の往復、削除リピート、アプリ切替、オフライン変換は未検証。[端末確認手順](build.md#4-端末で基準動作を記録する) に従い、OS・ABI・APK ハッシュと実測結果を追記する。
