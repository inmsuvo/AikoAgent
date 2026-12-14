package com.suvo.aiko.libterm.backend.shizuku;

import com.suvo.aiko.libterm.backend.shizuku.ILibTermShizukuShellCallback;

interface ILibTermShizukuShellService {
    long openSession(String cwd, ILibTermShizukuShellCallback callback);
    void write(long sessionId, in byte[] data);
    void close(long sessionId);
}
