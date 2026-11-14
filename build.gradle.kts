buildscript {
    repositories {
        mavenCentral()
    }
    dependencies {

        classpath("org.springframework.boot:spring-boot-gradle-plugin:3.3.5")

    }
}

plugins {
    java
}

apply(plugin = "org.springframework.boot")

group = "ru.app"
version = "0.0.1-SNAPSHOT"

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(21)
    }
}

repositories {
    mavenCentral()
}

val springBootVersion = "3.3.5"

dependencies {
    implementation("org.projectlombok:lombok:1.18.48")
    annotationProcessor("org.projectlombok:lombok:1.18.48")

    testCompileOnly("org.projectlombok:lombok:1.18.48")
    testAnnotationProcessor("org.projectlombok:lombok:1.18.48")

    implementation("org.springframework.boot:spring-boot-starter-web:$springBootVersion")
    //implementation("org.springframework.boot")

    // Telegram Bot API client — step 1 only needs the plain client (sendMessage).
    // telegrambots-longpolling is added later, once the bot needs to receive
    // commands and feedback-rating callbacks (see architecture doc, "Telegram-бот").
    implementation("org.telegram:telegrambots-client:10.3.0")

    // HTML parsing for site/channel scrapers (see ru.app.sources.*)
    implementation("org.jsoup:jsoup:1.21.1")

    // Reads event-scoring.yaml (ru.app.classification). Spring Boot already brings
    // this library in; it is declared because the code uses it directly.
    implementation("org.yaml:snakeyaml:2.2")

    // Persistence (Postgres via Docker Compose, Liquibase-managed schema).
    // No io.spring.dependency-management plugin is applied here (see the
    // buildscript note at the top of this file), so versions are pinned
    // explicitly to what Spring Boot 3.3.x itself manages.
    implementation("org.springframework.boot:spring-boot-starter-data-jpa:$springBootVersion")
    implementation("org.liquibase:liquibase-core:4.29.2")
    runtimeOnly("org.postgresql:postgresql:42.7.4")

    testImplementation("org.springframework.boot:spring-boot-starter-test:$springBootVersion")
}

tasks.test {
    useJUnitPlatform()
}
