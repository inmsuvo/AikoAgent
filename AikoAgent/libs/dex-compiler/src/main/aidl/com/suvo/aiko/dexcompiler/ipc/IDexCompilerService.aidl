package com.suvo.aiko.dexcompiler.ipc;

import android.os.Bundle;

interface IDexCompilerService {
    void warmUp();
    Bundle compile(in Bundle request);
}
