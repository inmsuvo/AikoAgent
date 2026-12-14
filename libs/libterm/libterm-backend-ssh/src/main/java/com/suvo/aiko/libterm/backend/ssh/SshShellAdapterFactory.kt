package com.suvo.aiko.libterm.backend.ssh

import com.suvo.aiko.libterm.SshOpenOptions

internal interface SshShellAdapterFactory {
    suspend fun open(options: SshOpenOptions): SshShellAdapter
}
