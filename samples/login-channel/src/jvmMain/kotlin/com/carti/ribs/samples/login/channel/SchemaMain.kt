package com.carti.ribs.samples.login.channel

import java.io.File
import kotlin.system.exitProcess

/** `generateLoginSchema` 태스크가 부른다. 인자 하나(출력 파일)에 스키마 JSON을 쓴다. */
fun main(args: Array<String>) {
    if (args.size != 1) {
        System.err.println("usage: SchemaMain <out.json>")
        exitProcess(2)
    }
    val output = File(args[0])
    output.parentFile?.mkdirs()
    output.writeText(LoginChannelContract.schema().toString() + "\n")
}
