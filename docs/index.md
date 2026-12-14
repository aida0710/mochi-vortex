# Mochi Vortex

Mochi Vortexは、Discordサーバーの荒らし対策とモデレーションを支援するBotです。

- [導入](setup.md): サーバーへの追加、セルフホスト
- [コマンド一覧](commands.md)
- [ストライクと処罰、AutoMod](automod.md)
- [ログ](logs.md)
- [Webの設定画面](web.md)
- [データの取り扱い](privacy.md)
- [本家との違い](differences.md)
- [開発](development.md): ソースの構成、ビルド、テスト、翻訳

## 初期設定

1. [導入](setup.md)の手順で、Botをサーバーに追加します。
2. `/log`でモデレーションログの出力先を設定します（例: `/log type:Moderation Logs channel:#mod-log`）。
3. `/punishment`で処罰を1つ以上設定します（例: ストライク3でミュート30分、5でBAN）。
4. `/setup automod`で、AutoModを推奨設定で有効にします。
5. `/settings`で現在の設定を確認します。

Botの言語は、サーバーごとに`/language`で日本語と英語から選択できます。

## 権利表示

- Mochi Vortexは、John Grosh（jagrosh）さんの[Vortex](https://github.com/jagrosh/Vortex)をベースにしています。ライセンスはApache License 2.0です。
- アイコンは[いらすとや](https://www.irasutoya.com/)の素材です。
