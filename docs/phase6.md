# Phase 6　品質・互換性検証

検証の基準は Phase 5 の `cfccb39`。端末での確認と JVM での検査を区別する。対象の minSdk は 24、targetSdk は 35。テストに使うのは合成データのみ。

## 1. 入力面と入力先の切替

`adb devices -l` は接続先 0 件。SDK に emulator とシステムイメージがなく、AVD と `/dev/kvm` もない。実機・エミュレーターでのアプリ間切替は未確認。

Robolectric 4.14.1 の API 24 と 35 で切替テストが成功した。[ImeCompatibilityTest](../app/src/test/java/io/github/soichi11208/zinna/ime/ImeCompatibilityTest.kt) は IME サービスに EditText の InputConnection を渡し、キーボード View に押下と解放を送る。日本語 → 英数 → 記号 1 → 記号 2 と切り替えて数字を入力し、入力先を変えた後の数字が新しい欄にだけ入ることを検査する。別プロセスのアプリ切替や OS の IME 選択は再現しない。Android 用の libmozc.so はホスト JVM でロードされず、辞書変換や学習は検証対象外。

端末ではブラウザ、メッセージアプリ、エディタ、WebView 間で `nihongo` の変換と確定、英数の `make -j8`、未確定のままのフォーカス移動、IME 切替、バックグラウンド復帰を試す。旧設定の復元後も QWERTY が開くことを確認する。

## 2. 入力欄別の検証

API 24・35 の Robolectric で 6 種の欄を検査した。URL は数字とスラッシュ、メールは数字と @、数値と数値パスワードは数字、文字パスワードは数字と記号を EditText に直接入力した。複数行欄は改行が 1 つ入り、単一行の検索欄は改行を挿入せず検索アクションが届いた。

入力先を変えた直後、文字入力より先に特殊キーを送ると、前の入力欄の文脈が残り得た。入力開始時に文脈を空にして入力種別を設定するようにした。通常・可視・Web・数値の 4 種のパスワードで、文脈生成時に前方テキストの取得関数を呼ばず、Mozc の PASSWORD が設定されることを検査した。

完了印は上記の自動検証範囲を示す。実ブラウザの URL 補完、WebView、各アプリ独自の入力制限、候補の抑制や Mozc が実際に学習しないことは未確認。実機確認には架空のデータを使う。

## 3. 未確定文字列・候補と復旧

API 24・35 のテストで合成した Mozc の応答を描画処理に渡した。未確定文字と候補の表示後に null 応答を与え、候補と合成範囲が消え、文字を失わず次の入力ができることを確認した。入力終了時と再開時に押下・リピート・Shift を解除し、終了時は文脈も破棄する。別の欄へ移った後に前のキーを離しても新しい欄へ入らず、前の候補が残らないことを確認した。

応答消失時にはセッションの文脈もリセットする。null 応答の検査はプロセスクラッシュの再現ではない。実際の異常終了、端末再起動、辞書や設定を保持した状態での再接続は未検証。端末ではテスト用プロファイルで IME プロセスを終了し、再度入力欄を開いて変換・確定できることを確認する。

## 4. Unicode 削除

待機中の Backspace が UTF-16 の 1 単位を削除しており、補助文字の片側だけを残し得た。通常欄では直前の最大 128 UTF-16 単位から Android ICU で文字境界を求め、コードポイント数を指定して削除するよう変更した。API 24 の初回テストでは 👍🏽 の肌色修飾だけが消えた。旧 ICU が分ける修飾子と ZWJ の連結を補い、再検査した。

API 24・35 の EditText で前後の文字を保ち、あ、Ａ、A、𠮷、😀、結合濁点、結合アクセント、✈️、👍🏽、🇯🇵、👩‍💻 をそれぞれ 1 タップで削除できた。絵文字を含む範囲選択の削除も成功した。 英字 x と y の間に ZWJ を置いた場合は y だけを削除し、前の英字と ZWJ が残ることも検査した。

パスワード欄と周辺文字列を取得できない欄ではコードポイント 1 個を削除する。パスワード欄で 😀 のサロゲートペアが残らないことを確認した。複合絵文字全体の一括削除はこの場合の対象外。128 単位を超える結合列、未知の絵文字、独自 InputConnection による削除拒否は未検証。

## 5. 描画とアクセシビリティ

縦 390 × 844 dp・mdpi で API 24・35 のタップ入力を検査した。横 844 × 390 dp・xhdpi・夜間モードでは API 35 のネイティブ描画でパネルを Bitmap に描き、高さが画面の 60% 以内で、Enter キー内の画素がテーマのアクション色と一致することを確認した。APK の PNG 16 件は通知用の画像などで、mdpi・hdpi・xhdpi を含む。アプリのアイコンと Undo はベクター XML。

入力モードの「かな」を contentDescription から検索できた。一方、文字キーは一枚の View に描かれ、キー別の仮想アクセシビリティノードがない。TalkBack での各キーの探索・入力は課題。実機の画面回転、拡大表示、色の視認性、他の密度や端末固有の描画は未確認。

## 6. 外部キーボード

IME 独自の物理キー変換処理はない。API 24・35 で KEYCODE_A の押下と解放を IME に渡してどちらも消費されず、テスト側で同じイベントを EditText に送ると小文字 a が 1 文字入った。完了印はこの受け渡しの検査に限る。OS による配送、USB・Bluetooth 機器の接続・切断、JIS/US 配列、修飾キー、物理キーでの日本語変換、ソフトキーボードの自動開閉は未検証。

## 7. APK 検査

リポジトリ直下で以下を実行した。JDK 21、Android SDK 35、Build Tools 35.0.0、既存の Mozc ビルド成果物を使用。検査スクリプトは Python 3 の標準ライブラリ、GNU readelf、Build Tools の apksigner・aapt2・zipalign を PATH から利用する。

```sh
make check
python3 scripts/verify_debug_apks.py
```

- Universal と arm64-v8a、armeabi-v7a、x86、x86_64 の debug APK 計 5 本で署名、ZIP の CRC、16 KiB の zipalign 検査が成功した。
- 各 ABI に libmozc.so と libandroidx.graphics.path.so がある。ELF の機種は ABI と一致し、LOAD のアラインメントは 0x4000。libmozc.so は jniLibs の入力と一致し、MozcJNI_initialize のシンボル名を含む。16 KiB ページの端末でのロード・実行は未確認。
- QWERTY の JSON 4 件と assets/mozc.data は入力ファイルとバイト単位で一致した。辞書は 37,806,336 バイト、SHA-256 は `914cc41fc215225dc1e99e5adbbc1cd1393c49ba4ad2f5854acf57d9261b6da2`。追加辞書はビルド時に統合する構成。各語の収録・変換結果は未確認。
- パッケージは `io.github.soramimi.mimizc.debug`。IME サービスは BIND_INPUT_METHOD で保護され、ja_JP の keyboard を宣言する。要求権限はアプリ固有の署名権限 DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION のみ。INTERNET はなく、allowBackup は false。
- APK 内のファイル名を license・notice・copying・copyright で検索した結果は 0 件。画面やバイナリ内部の表記の有無までは判定していない。[上流調査](build.md) のとおり、LICENSE の Unlicense OR MIT-0 と上流 README・NOTICE の Apache-2.0 が一致しない。NOTICE は現ツリーにない ic_clipboard.xml も参照する。配布前に上流の適用条件、Mozc・IPAdic・Bootstrap Icons の通知、追加辞書の再配布条件、EDICT・Wikipedia 由来データの帰属・継承条件と版を確認し、必要な表示を同梱する。配布可否は未判定。

## 総合結果

ユニットテストは app 81 件（うち ImeCompatibilityTest 19 件）、mozc 10 件の合計 91 件が成功。失敗・エラー・スキップは 0 件。テスト内で IME を起動する onCreateInputMethodInterface に非推奨 API のコンパイラ警告がある。

`make check` は debug APK 生成・テスト・lint の全段階で成功。lint はエラー 0 件。Robolectric の依存指定をバージョンカタログに移し、初回の UseTomlInstead 警告を解消した。残る警告は app 3 件（RedundantLabel、DataExtractionRules、ClickableViewAccessibility）、mozc 1 件（ApplySharedPref）。別途 app に情報 2 件（AutoboxingStateCreation）がある。APK 検査スクリプトも終了コード 0。今回の Universal 版の SHA-256 は `fcae1b94100cec7fc0316a88a4004ff85ea3ddab739ae2b74150ce0cdca76740`。

PLAN.md の 7 項目中 5 項目に検査範囲を明記して完了印を付けた。アプリ間切替とクラッシュ復旧は実機またはエミュレーターでの確認が必要なため未完了。現時点でサポート対象の OS・端末は確定しない。
