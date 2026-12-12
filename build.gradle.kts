import org.apache.commons.lang3.SystemUtils
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream
plugins {
    idea
    java
    id("gg.essential.loom") version "0.10.0.+"
    id("dev.architectury.architectury-pack200") version "0.1.3"
    id("com.github.johnrengelman.shadow") version "7.1.2"
}
//Constants:
val baseGroup: String by project
val mcVersion: String by project
val version: String by project
val mixinGroup = "$baseGroup.mixin"
val modid: String by project
val jarName: String by project
val transformerFile = file("src/main/resources/accesstransformer.cfg")

// 旧客户端源码引用的是 Java 21 编译的补丁 MC；Forge 分支用 Java 8 编译器，
// 因此只在 build/ 下生成 major-52 的签名 stub，绝不改 libs/ 原 jar。
val makeCompileStubs by tasks.registering {
    inputs.files("libs/minecraft-deobf.jar", "libs/libraries.jar")
    outputs.dir(layout.buildDirectory.dir("stubs"))
    doLast {
        val stubs = layout.buildDirectory.dir("stubs").get().asFile
        stubs.mkdirs()
        mapOf(
            "libs/minecraft-deobf.jar" to "minecraft-deobf-java8.jar",
            "libs/libraries.jar" to "libraries-java8.jar"
        ).forEach { (source, target) ->
            ZipFile(source).use { input ->
                ZipOutputStream(File(stubs, target).outputStream()).use { output ->
                    for (entry in input.entries()) {
                        var data = input.getInputStream(entry).readBytes()
                        if (entry.name.endsWith(".class") && data.size >= 8
                            && data[6].toInt() == 0 && data[7].toInt() > 52) {
                            data[6] = 0
                            data[7] = 52
                        }
                        output.putNextEntry(ZipEntry(entry.name))
                        output.write(data)
                        output.closeEntry()
                    }
                }
            }
        }
    }
}

// Toolchains:
java {
    toolchain.languageVersion.set(JavaLanguageVersion.of(8))
}
// Minecraft 1.8.9's LaunchWrapper requires Java 8 at runtime.
tasks.named<JavaExec>("runClient") {
    javaLauncher.set(javaToolchains.launcherFor {
        languageVersion.set(JavaLanguageVersion.of(8))
    })
}
// Minecraft configuration:
loom {
    log4jConfigs.from(file("log4j2.xml"))
    launchConfigs {
        "client" {
            // Mod ships its own ASM coremod (no Mixin). Load it into the dev launch so
            // patched members (aEg/bUO ...) and hook injection are present at runtime.
            property("fml.coreMods.load", "com.alan.clients.core.AxtroxxLoadingPlugin")
        }
    }
    runConfigs {
        "client" {
            if (SystemUtils.IS_OS_MAC_OSX) {
                // This argument causes a crash on macOS
                vmArgs.remove("-XstartOnFirstThread")
            }
        }
        remove(getByName("server"))
    }
    forge {
        pack200Provider.set(dev.architectury.pack200.java.Pack200Adapter())
	    if (transformerFile.exists()) {
			println("Installing access transformer")
		    accessTransformer(transformerFile)
	    }
    }
}
sourceSets.main {
    output.setResourcesDir(sourceSets.main.flatMap { it.java.classesDirectory })
}
// Dependencies:
repositories {
    mavenCentral()
    maven("https://repo.spongepowered.org/maven/")
    // If you don't want to log in with your real minecraft account, remove this line
    maven("https://pkgs.dev.azure.com/djtheredstoner/DevAuth/_packaging/public/maven/v1")
}
val shadowImpl: Configuration by configurations.creating {
    configurations.implementation.get().extendsFrom(this)
}
dependencies {
    minecraft("com.mojang:minecraft:1.8.9")
    mappings("de.oceanlabs.mcp:mcp_stable:22-1.8.9")
    forge("net.minecraftforge:forge:1.8.9-11.15.1.2318-1.8.9")
    implementation("com.google.code.gson:gson:2.10.1")
    compileOnly(files("gradle/lombok-1.18.22.jar"))
    compileOnly(files("gradle/asm-9.4.jar"))
    compileOnly(files("build/stubs/minecraft-deobf-java8.jar", "build/stubs/libraries-java8.jar"))
    // If you don't want to log in with your real minecraft account, remove this line
    runtimeOnly("me.djtheredstoner:DevAuth-forge-legacy:1.2.1")
}
// Tasks:
tasks.withType(JavaCompile::class) {
    options.encoding = "UTF-8"
}
tasks.named<JavaCompile>("compileJava") {
    dependsOn(makeCompileStubs)
    classpath = files("build/stubs/minecraft-deobf-java8.jar", "build/stubs/libraries-java8.jar") + classpath
    options.compilerArgs.addAll(listOf("-Xmaxerrs", "1000"))
}
tasks.withType(org.gradle.jvm.tasks.Jar::class) {
    archiveBaseName.set(jarName)
    manifest.attributes.run {
        this["FMLCorePluginContainsFMLMod"] = "true"
        this["FMLCorePlugin"] = "com.alan.clients.core.AxtroxxLoadingPlugin"
        this["ForceLoadAsMod"] = "true"
	    if (transformerFile.exists())
			this["FMLAT"] = "${modid}_at.cfg"
    }
}
val compileMcpCoreMerger by tasks.registering(JavaCompile::class) {
    source = fileTree("gradle/tools") { include("McpCoreMerger.java", "OptifineBackporter.java") }
    classpath = files("gradle/asm-9.4.jar", "gradle/asm-tree-9.4.jar", "gradle/asm-commons-9.4.jar")
    destinationDirectory.set(layout.buildDirectory.dir("tools/mcp-core-merger"))
    options.release.set(8)
}
val generateMergedMc by tasks.registering(JavaExec::class) {
    dependsOn(compileMcpCoreMerger, "compileJava")
    mainClass.set("McpCoreMerger")
    classpath = files(
        layout.buildDirectory.dir("tools/mcp-core-merger"),
        "gradle/asm-9.4.jar",
        "gradle/asm-tree-9.4.jar",
        "gradle/asm-commons-9.4.jar"
    )
    val output = layout.buildDirectory.dir("generated/mcp-core")
    inputs.files(
        "libs/minecraft-deobf.jar",
        "gradle/mappings/forge-minecraft-srg.jar",
        "gradle/mappings/mappings-srg-named.srg",
        "gradle/mappings/rise-custom-to-srg.srg",
        "gradle/mappings/rise-custom-methods-to-srg.srg",
        "gradle/mappings/rise-class-aliases.srg",
        "gradle/mappings/axtroxx-hooks.txt",
        "gradle/mappings/merge-conflicts.txt",
        "${gradle.gradleUserHomeDir}/caches/essential-loom/1.8.9/forge/1.8.9-11.15.1.2318-1.8.9/forge-universal.jar"
    )
    outputs.dir(output)
    args(
        "libs/minecraft-deobf.jar",
        "gradle/mappings/forge-minecraft-srg.jar",
        "gradle/mappings/mappings-srg-named.srg",
        "gradle/mappings/rise-custom-to-srg.srg",
        "gradle/mappings/rise-custom-methods-to-srg.srg",
        "gradle/mappings/rise-class-aliases.srg",
        "gradle/mappings/axtroxx-hooks.txt",
        "gradle/mappings/merge-conflicts.txt",
        output.get().asFile.absolutePath,
        "${gradle.gradleUserHomeDir}/caches/essential-loom/1.8.9/forge/1.8.9-11.15.1.2318-1.8.9/forge-universal.jar"
    )
}
tasks.processResources {
    dependsOn(generateMergedMc)
    from(layout.buildDirectory.dir("generated/mcp-core")) {
        into("axtroxx/merged-mc")
    }
    inputs.property("version", project.version)
    inputs.property("mcversion", mcVersion)
    inputs.property("modid", modid)
    inputs.property("basePackage", baseGroup)
    filesMatching(listOf("mcmod.info", "mixins.$modid.json","version.json")) {
        expand(inputs.properties)
    }
    rename("accesstransformer.cfg", "META-INF/${modid}_at.cfg")
}
val remapJar by tasks.named<net.fabricmc.loom.task.RemapJarTask>("remapJar") {
    archiveClassifier.set("mapped")
    destinationDirectory.set(layout.buildDirectory.dir("intermediates"))
    from(tasks.shadowJar)
    input.set(tasks.shadowJar.get().archiveFile)
}
val compileMemberRemapper by tasks.registering(JavaCompile::class) {
    source = fileTree("gradle/tools") { include("MemberRemapper.java", "OptifineInterfaceRemapper.java") }
    classpath = files("gradle/asm-9.4.jar", "gradle/asm-tree-9.4.jar", "gradle/asm-commons-9.4.jar")
    destinationDirectory.set(layout.buildDirectory.dir("tools/member-remapper"))
    options.release.set(8)
}
val forgeBaseJar = layout.buildDirectory.file("intermediates/$jarName-${project.version}-base.jar")
val productionJar = layout.buildDirectory.file("libs/$jarName-${project.version}.jar")
val remapCustomMembers by tasks.registering(JavaExec::class) {
    dependsOn(compileMemberRemapper, "remapJar")
    mainClass.set("MemberRemapper")
    classpath = files(
        layout.buildDirectory.dir("tools/member-remapper"),
        "gradle/asm-9.4.jar",
        "gradle/asm-tree-9.4.jar",
        "gradle/asm-commons-9.4.jar"
    )
    val remappedJar = tasks.named<net.fabricmc.loom.task.RemapJarTask>("remapJar").get().archiveFile
    inputs.file(remappedJar)
    inputs.files(
        "gradle/mappings/official-to-named.srg",
        "gradle/mappings/rise-class-aliases.srg",
        "gradle/mappings/named-to-srg.srg",
        "gradle/mappings/rise-custom-to-srg.srg",
        "gradle/mappings/rise-custom-methods-to-srg.srg",
        "gradle/mappings/forge-obf-aliases.srg"
    )
    outputs.file(forgeBaseJar)
    args(
        remappedJar.get().asFile.absolutePath,
        forgeBaseJar.get().asFile.absolutePath,
        "gradle/mappings/official-to-named.srg",
        "gradle/mappings/rise-class-aliases.srg",
        "gradle/mappings/named-to-srg.srg",
        "gradle/mappings/rise-custom-to-srg.srg",
        "gradle/mappings/rise-custom-methods-to-srg.srg",
        "gradle/mappings/forge-obf-aliases.srg"
    )
}
val compileNotchRemapper by tasks.registering(JavaCompile::class) {
    source = fileTree("gradle/tools") { include("NotchRemapper.java") }
    classpath = files("gradle/asm-9.4.jar", "gradle/asm-tree-9.4.jar", "gradle/asm-commons-9.4.jar")
    destinationDirectory.set(layout.buildDirectory.dir("tools/notch-remapper"))
    options.release.set(8)
}
val remapToNotch by tasks.registering(JavaExec::class) {
    dependsOn(compileNotchRemapper, "bundleForgeJar")
    mainClass.set("NotchRemapper")
    classpath = files(
        layout.buildDirectory.dir("tools/notch-remapper"),
        "gradle/asm-9.4.jar",
        "gradle/asm-tree-9.4.jar",
        "gradle/asm-commons-9.4.jar"
    )
    val notchDebugJar = layout.buildDirectory.file("libs/$jarName-${project.version}-notch-debug.jar")
    inputs.file(productionJar)
    inputs.files(
        "gradle/mappings/named-to-official-classes.srg",
        "gradle/mappings/named-to-official-fields.srg",
        "gradle/mappings/named-to-official-methods.srg"
    )
    outputs.file(notchDebugJar)
    args(
        productionJar.get().asFile.absolutePath,
        notchDebugJar.get().asFile.absolutePath,
        "gradle/mappings/named-to-official-classes.srg",
        "gradle/mappings/named-to-official-fields.srg",
        "gradle/mappings/named-to-official-methods.srg"
    )
}
tasks.jar {
    archiveClassifier.set("without-deps")
    destinationDirectory.set(layout.buildDirectory.dir("intermediates"))
    exclude("Start.class")
}
val optifineJar = layout.buildDirectory.file("optifine-only.jar")
val extractOptifine by tasks.register("extractOptifine", org.gradle.api.tasks.bundling.Zip::class.java) {
    from(zipTree("libs/minecraft-deobf.jar")) {
        include("net/optifine/**")
    }
    archiveFileName.set("optifine-only.jar")
    destinationDirectory.set(layout.buildDirectory)
}
val optifineJava8Jar = layout.buildDirectory.file("optifine-java8.jar")
val backportOptifine by tasks.registering(JavaExec::class) {
    dependsOn(compileMcpCoreMerger, extractOptifine)
    mainClass.set("OptifineBackporter")
    classpath = files(
        layout.buildDirectory.dir("tools/mcp-core-merger"),
        "gradle/asm-9.4.jar",
        "gradle/asm-tree-9.4.jar",
        "gradle/asm-commons-9.4.jar"
    )
    inputs.file(optifineJar)
    outputs.file(optifineJava8Jar)
    args(optifineJar.get().asFile.absolutePath, optifineJava8Jar.get().asFile.absolutePath)
}
val optifineInterfacesJar = layout.buildDirectory.file("optifine-interfaces.jar")
val remapOptifineInterfaces by tasks.registering(JavaExec::class) {
    dependsOn(compileMemberRemapper, backportOptifine)
    mainClass.set("OptifineInterfaceRemapper")
    classpath = files(
        layout.buildDirectory.dir("tools/member-remapper"),
        "gradle/asm-9.4.jar",
        "gradle/asm-tree-9.4.jar",
        "gradle/asm-commons-9.4.jar"
    )
    inputs.file(optifineJava8Jar)
    inputs.file("gradle/mappings/named-to-srg.srg")
    outputs.file(optifineInterfacesJar)
    args(
        optifineJava8Jar.get().asFile.absolutePath,
        optifineInterfacesJar.get().asFile.absolutePath,
        "gradle/mappings/named-to-srg.srg"
    )
}
val optifineSrgJar = layout.buildDirectory.file("optifine-srg.jar")
val remapOptifine by tasks.registering(JavaExec::class) {
    dependsOn(compileMemberRemapper, remapOptifineInterfaces)
    mainClass.set("MemberRemapper")
    classpath = files(
        layout.buildDirectory.dir("tools/member-remapper"),
        "gradle/asm-9.4.jar",
        "gradle/asm-tree-9.4.jar",
        "gradle/asm-commons-9.4.jar"
    )
    inputs.file(optifineInterfacesJar)
    inputs.files(
        "gradle/mappings/official-to-named.srg",
        "gradle/mappings/rise-class-aliases.srg",
        "gradle/mappings/named-to-srg.srg",
        "gradle/mappings/rise-custom-to-srg.srg",
        "gradle/mappings/rise-custom-methods-to-srg.srg",
        "gradle/mappings/forge-obf-aliases.srg"
    )
    outputs.file(optifineSrgJar)
    args(
        optifineInterfacesJar.get().asFile.absolutePath,
        optifineSrgJar.get().asFile.absolutePath,
        "gradle/mappings/official-to-named.srg",
        "gradle/mappings/rise-class-aliases.srg",
        "gradle/mappings/named-to-srg.srg",
        "gradle/mappings/rise-custom-to-srg.srg",
        "gradle/mappings/rise-custom-methods-to-srg.srg",
        "gradle/mappings/forge-obf-aliases.srg"
    )
}
tasks.shadowJar {
    destinationDirectory.set(layout.buildDirectory.dir("intermediates"))
    archiveClassifier.set("non-obfuscated-with-deps")
    configurations = listOf(shadowImpl)
    exclude("Start.class")
    doLast {
        configurations.forEach {
            println("Copying dependencies into mod: ${it.files}")
        }
    }
    // If you want to include other dependencies and shadow them, you can relocate them in here
    fun relocate(name: String) = relocate(name, "$baseGroup.deps.$name")
}
val bundleForgeJar by tasks.register("bundleForgeJar", org.gradle.api.tasks.bundling.Jar::class.java) {
    dependsOn(remapCustomMembers, remapOptifine)
    archiveFileName.set("$jarName-${project.version}.jar")
    destinationDirectory.set(layout.buildDirectory.dir("libs"))
    from(zipTree(forgeBaseJar))
    from(zipTree(optifineSrgJar))
    from(zipTree("gradle/libraries/viaversion-4.10.2.jar")) { include("com/viaversion/**", "assets/**") }
    from(zipTree("gradle/libraries/viabackwards-4.10.2.jar")) { include("com/viaversion/**", "assets/**") }
    from(zipTree("gradle/libraries/viarewind-3.1.2.jar")) { include("com/viaversion/**", "assets/**") }
    // 运行期必需依赖：开发环境靠 libs/libraries.jar 在 classpath 上，发布 jar 必须自带，
    // 否则别人的 Forge 只加载 mods/ 里的 jar，一进游戏就 NoClassDefFoundError。
    //
    // 只打 MC 1.8.9 / Forge 运行时不提供（或版本过旧）的包：
    //  - gson 2.9.0：代码用 JsonParser.parseString(2.8.6+)，MC 自带 2.2.4 会 NoSuchMethodError
    //  - org.json / javax.websocket+Tyrus / org.yaml / icu / commons-lang3：MC 完全不提供
    // guava/netty/http/commons-io/authlib 由 MC 启动器提供，故意不打，避免遮蔽高版本引发冲突。
    from(zipTree("libs/libraries.jar")) {
        include(
            "org/yaml/**",                      // 配置
            "org/json/**",                      // 后端包/校验
            "com/google/gson/**",               // 需要 2.8.6+ API
            "org/apache/commons/lang3/**",      // StringUtils/RandomUtils（MC 1.8.9 不提供 lang3）
            "javax/websocket/**",               // WebSocket API
            "org/glassfish/tyrus/**",           // WebSocket 实现
            "javax/annotation/**",              // Tyrus 运行时注解
            "javax/activation/**",              // Tyrus 运行时
            "com/ibm/icu/**",                   // 字体 Bidi/ArabicShaping
            "META-INF/services/javax.websocket*" // 让 ContainerProvider 找到 Tyrus 实现
        )
    }
    duplicatesStrategy = org.gradle.api.file.DuplicatesStrategy.EXCLUDE
}
tasks.assemble.get().dependsOn("remapJar", bundleForgeJar)
