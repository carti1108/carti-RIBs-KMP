package com.carti.ribs.swiftgen

import java.io.File
import kotlin.system.exitProcess

/** `ribs-swift-gen <schema.json> <out.swift>`: 스키마 JSON에서 Swift 파일 하나를 만든다. */
public fun main(args: Array<String>) {
    if (args.size != 2) {
        System.err.println("usage: ribs-swift-gen <schema.json> <out.swift>")
        exitProcess(2)
    }
    val output = File(args[1])
    output.parentFile?.mkdirs()
    output.writeText(SwiftGenerator.generate(File(args[0]).readText()))
}
