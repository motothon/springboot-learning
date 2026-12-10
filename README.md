# 手元の PC で学習アプリを動かす

このアプリは、あなたの PC のブラウザで Spring Boot と Thymeleaf を確認する学習用アプリです。公開用のサーバーには置きません。

## JDK 21 をインストールする

[Windows 向け Temurin 21 のダウンロードページ](https://adoptium.net/temurin/releases/?version=21&os=windows) から JDK 21 をインストールしてください。

## Git for Windows をインストールする

[Git for Windows のダウンロードページ](https://git-scm.com/download/win) から Git をインストールしてください。

## リポジトリをクローンする

```
git clone https://github.com/motothon/springboot-learning.git
cd springboot-learning
```

## アプリを起動する

```
mvnw.cmd spring-boot:run
```

## ブラウザで開く

http://localhost:8080 を開いてください。

## アプリを止める

起動したターミナルで Ctrl+C を押してください。

## ポートを変える

`src/main/resources/application.properties` の `server.port` を編集してください。保存したあと、`http://localhost:` にあなたが書いたポート番号を続けた URL を開いてください。

## テストを実行する

```
mvnw.cmd -B verify
```

終了コードが 0 なら、検証は成功です。
