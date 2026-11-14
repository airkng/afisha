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

    testImplementation("org.springframework.boot:spring-boot-starter-test:$springBootVersion")
}

tasks.test {
    useJUnitPlatform()
}
