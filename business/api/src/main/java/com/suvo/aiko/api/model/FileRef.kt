package com.suvo.aiko.api.model

// WHY: trailing '/' marks directories and files are never copied, so path is the sole source of truth (persisted only as <zfr-files> text).
data class FileRef(val path: String)
