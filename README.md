# mimizc-android（Android版Mimizc）

[English](README_en.md)

mimizc-android は、QWERTY 配列に特化した Android 向け日本語入力システム（IME）です。
日本語のローマ字入力と英数字入力に同じ QWERTY 配列を使い、かな漢字変換は [Mozc](https://github.com/google/mozc) を使って端末内で行います。

デスクトップ版 Mimizc とは独立して開発しています。

## ベースとなったプロジェクト

Android 向けのオープンソース日本語 IME [zinna-IME](https://github.com/soichi11208/Zinna-IME) をベースにしています。

## 開発資料

- [Arch Linux でのローカルビルド（Makefile）](docs/arch-linux.md)
- [ビルド手順・検証結果](docs/phase2.md)
- [Phase 3 の変更点と検証結果](docs/phase3.md)
- [QWERTY 配列の変更方法](docs/layout.md)
- [Phase 4 の変更点と検証結果](docs/phase4.md)
- [Phase 5 の試作配列と実機確認手順](docs/phase5.md)
- [Phase 6 の品質・互換性検証](docs/phase6.md)
- [開発計画](PLAN.md)
- [ライセンスと配布前の確認事項](docs/build.md#ライセンスと配布前の確認)

## 配列の編集例

英数面は [qwerty_ascii.json](app/src/main/assets/layouts/qwerty_ascii.json) を直接編集します。Enter を 1.6 から 1.8 に広げるには、同じ行の Space を 2.3 から 2.1 に縮めます。キーの移動は `keys` 内でオブジェクトごと並べ替え、追加時は面内で一意な ID を割り当てます。変更後は `make check` で検証します。
