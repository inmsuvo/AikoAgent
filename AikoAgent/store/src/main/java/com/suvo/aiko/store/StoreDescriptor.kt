package com.suvo.aiko.store

data class StoreDescriptor(
    val id: String,
    val relativePath: String,
    val defaultJson: String = "{}"
)
