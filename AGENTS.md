# エージェント向けメモ

## スタック

- Java 21
- Spring Boot 4.2.0（`spring-boot-starter-parent`）
- Maven Wrapper。Maven は 3.10.2。版は `.mvn/wrapper/maven-wrapper.properties` の `distributionUrl`
- Thymeleaf
- ポートは 8080。`src/main/resources/application.properties` の `server.port`
- JPA は使わない
- H2 は使わない

依存は次の 4 つ。

- `org.springframework.boot:spring-boot-starter-webmvc`
- `org.springframework.boot:spring-boot-starter-thymeleaf`
- `org.springframework.boot:spring-boot-starter-validation`
- `org.springframework.boot:spring-boot-starter-webmvc-test`（テストスコープ）

## コマンド

```
./mvnw -B verify
./mvnw spring-boot:run
mvnw.cmd -B verify
mvnw.cmd spring-boot:run
```

## フォルダ

```
src/main/java/com/motothon/learning/
    LearningApplication.java
    controller/
    service/
    dto/
    repository/package-info.java
    exception/package-info.java
src/main/resources/application.properties
src/main/resources/templates/index.html
src/test/java/com/motothon/learning/controller/
src/test/java/com/motothon/learning/service/
.github/workflows/ci.yml
```

## レイヤ

- controller は薄く、コンストラクタ注入を使う
- service が振る舞いを持つ
- repository は永続化用で、空である
- dto の型は record である
- exception はエラー型用で、空である

## 秘密情報

秘密、トークン、パスワード、本物の接続文字列をリポジトリに置かない。
