# Mochi Vortex

Mochi Vortexは、Discordサーバーの荒らし対策とモデレーションを支援するBotです。フォーラムの投稿の対応状況の管理と、チャットに応じたレベルの機能もあります。

- [導入](setup.md): サーバーへの追加、セルフホスト
- [コマンド一覧](commands.md)
- [ストライクと処罰、AutoMod](automod.md)
- [ログ](logs.md)
- [フォーラム管理](forums.md)
- [レベル](levels.md)
- [Webの設定画面](web.md)
- [データの取り扱い](privacy.md)
- [本家との違い](differences.md)
- [開発](development.md): ソースの構成、ビルド、テスト、翻訳

## 初期設定

1. [導入](setup.md)の手順で、Botをサーバーに追加します。
2. `/modlog`でモデレーションログの出力先を設定します（例: `/modlog channel:#mod-log`）。メッセージの編集・削除やメンバーの参加・退出も記録する場合は、`/custommessage standardlogs`で[標準のログ](logs.md#標準のログ)を追加します（例: `/custommessage standardlogs channel:#log`）。
3. `/setup recommended`で、処罰とAutoModを[推奨設定](automod.md#推奨設定)で有効にします。Webの設定画面の「概要」からも適用できます。
4. `/settings`で現在の設定を確認します。

Botの言語は、サーバーごとに`/language`で日本語と英語から選択できます。

## 権利表示

- Mochi Vortexは、John Grosh（jagrosh）さんの[Vortex](https://github.com/jagrosh/Vortex)をベースにしています。ライセンスはApache License 2.0です。
- アイコンは[いらすとや](https://www.irasutoya.com/)の素材です。
