package com.langsen.platform

expect class FilePicker {
    suspend fun pickFileToRead(): String?
    suspend fun pickFileToWrite(content: String, suggestedName: String)
}
