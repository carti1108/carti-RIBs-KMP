/*
 * multi-feature 모듈 의존 규칙 검사(ADR-0029 결정 4).
 * 각 모듈의 commonMain·commonTest 의존 선언(`project(...)`)을 읽어 계층·영역 경계를 어긴 줄을 모은다.
 * 모듈 종류는 경로와 이름 접미어로 정한다. 플랫폼 앱(android-app, export)은 조립 쪽이라 검사하지 않는다.
 */

val featurePrefix = ":samples:multi-feature:feature:"
val corePrefix = ":samples:multi-feature:core:"
val appRoot = ":samples:multi-feature:app-root"
val techAreas = listOf("network", "secure-storage", "secure-storage-channel")

/** 모듈 하나의 종류. [area]는 화면 이름이나 업무·기술 영역이다. */
data class ModuleKind(val layer: String, val area: String)

fun kindOf(path: String): ModuleKind? = when {
    path == ":ribs-core" -> ModuleKind("ribs-core", "")
    path == ":ribs-testing" -> ModuleKind("ribs-testing", "")
    path == ":ribs-channel" -> ModuleKind("ribs-channel", "")
    path == appRoot -> ModuleKind("app-root", "")
    path.startsWith(featurePrefix) -> {
        val name = path.removePrefix(featurePrefix)
        val layer = name.substringAfterLast('-')
        ModuleKind("feature-$layer", name.substringBeforeLast('-'))
    }
    path.startsWith(corePrefix) -> {
        val name = path.substringAfterLast(':')
        val layer = name.substringAfterLast('-')
        val area = name.substringBeforeLast('-')
        when {
            layer == "infrastructure" && area in techAreas -> ModuleKind("tech-infrastructure", area)
            layer == "testing" && area in techAreas -> ModuleKind("tech-testing", area)
            else -> ModuleKind(layer, area)
        }
    }
    else -> null
}

/** [from]이 [to]에 의존해도 되면 null, 아니면 어긴 규칙. [isTest]는 commonTest 선언이다. */
fun violation(from: ModuleKind, to: ModuleKind, isTest: Boolean): String? {
    if (from.layer == "app-root") return null
    val testDouble = to.layer in setOf("testing", "tech-testing", "feature-testing", "ribs-testing")
    if (isTest && testDouble) return null
    val ok = when (from.layer) {
        "feature-api" -> to.layer == "ribs-core" || to.layer == "domain" || to.layer == "feature-api"
        "feature-impl" -> to.layer == "ribs-core" || to.layer == "domain" || to.layer == "feature-api"
        "feature-testing" -> to.layer == "feature-api" && to.area == from.area
        "domain" -> to.layer == "domain" && to.area != from.area
        "data" -> to.layer == "domain" && to.area == from.area
        "infrastructure" -> (to.layer in setOf("data", "domain") && to.area == from.area) || to.layer == "tech-infrastructure"
        "tech-infrastructure" -> to.layer in setOf("tech-infrastructure", "ribs-core", "ribs-channel")
        "testing" -> to.layer in setOf("data", "domain") && to.area == from.area
        "tech-testing" -> to.layer == "tech-infrastructure" && to.area == from.area
        else -> true
    }
    return if (ok) null else "${from.layer}(${from.area}) → ${to.layer}(${to.area})"
}

/** 순환을 이루는 Domain 모듈 경로. 없으면 빈 목록. */
fun domainCycles(edges: List<Pair<String, String>>): List<String> {
    val graph = edges.groupBy({ it.first }, { it.second })
    val found = mutableListOf<String>()
    fun visit(node: String, stack: List<String>) {
        if (node in stack) {
            found += (stack.dropWhile { it != node } + node).joinToString(" → ")
            return
        }
        graph[node].orEmpty().forEach { visit(it, stack + node) }
    }
    graph.keys.forEach { visit(it, emptyList()) }
    // 같은 순환을 시작점만 바꿔 여러 번 찾으므로 모듈 집합으로 하나만 남긴다.
    return found.distinctBy { it.split(" → ").toSet() }
}

val declaredEdges = mutableListOf<Triple<String, String, Boolean>>()

gradle.projectsEvaluated {
    rootProject.allprojects
        .filter { it.path.startsWith(featurePrefix) || it.path.startsWith(corePrefix) || it.path == appRoot }
        .forEach { project ->
            project.configurations
                .filter { it.name.startsWith("commonMain") || it.name.startsWith("commonTest") }
                .forEach { configuration ->
                    configuration.dependencies.withType<ProjectDependency>().forEach { dependency ->
                        declaredEdges += Triple(project.path, dependency.path, configuration.name.startsWith("commonTest"))
                    }
                }
        }
}

val checkModuleDependencies = tasks.register("checkModuleDependencies") {
    group = "verification"
    description = "Checks multi-feature module dependency rules (ADR-0029)."
    val edges = declaredEdges
    doLast {
        val violations = edges.distinct().mapNotNull { (from, to, isTest) ->
            val fromKind = kindOf(from) ?: return@mapNotNull null
            val toKind = kindOf(to) ?: return@mapNotNull "$from → $to: 알 수 없는 모듈"
            violation(fromKind, toKind, isTest)?.let { "$from → $to${if (isTest) " (commonTest)" else ""}: $it" }
        }
        val domainEdges = edges.filter { (from, to, _) -> kindOf(from)?.layer == "domain" && kindOf(to)?.layer == "domain" }
            .map { (from, to, _) -> from to to }
        val cycles = domainCycles(domainEdges).map { "Domain 순환: $it" }
        val all = violations + cycles
        if (all.isNotEmpty()) {
            throw GradleException("모듈 의존 규칙 위반(ADR-0029):\n" + all.sorted().joinToString("\n"))
        }
    }
}

gradle.projectsEvaluated {
    project(":ribs-core").tasks.named("check") { dependsOn(checkModuleDependencies) }
}
