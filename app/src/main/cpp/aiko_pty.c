#include <jni.h>
#include <errno.h>
#include <fcntl.h>
#include <signal.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <sys/ioctl.h>
#include <sys/types.h>
#include <sys/wait.h>
#include <termios.h>
#include <unistd.h>
#include <android/log.h>

#define LOG_TAG "AikoPty"
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, __VA_ARGS__)

static void free_string_array(char **arr, int count) {
    if (!arr) return;
    for (int i = 0; i < count; i++) {
        free(arr[i]);
    }
    free(arr);
}

static char **jstring_array_to_c(JNIEnv *env, jobjectArray jarr, int *out_len) {
    if (!jarr) {
        *out_len = 0;
        char **empty = (char **)calloc(1, sizeof(char *));
        return empty;
    }
    jsize len = (*env)->GetArrayLength(env, jarr);
    char **res = (char **)calloc((size_t)len + 1, sizeof(char *));
    if (!res) {
        *out_len = 0;
        return NULL;
    }
    for (jsize i = 0; i < len; i++) {
        jstring jstr = (jstring)(*env)->GetObjectArrayElement(env, jarr, i);
        if (jstr) {
            const char *utf = (*env)->GetStringUTFChars(env, jstr, NULL);
            res[i] = utf ? strdup(utf) : strdup("");
            if (utf) (*env)->ReleaseStringUTFChars(env, jstr, utf);
            (*env)->DeleteLocalRef(env, jstr);
        } else {
            res[i] = strdup("");
        }
    }
    res[len] = NULL;
    *out_len = (int)len;
    return res;
}

static int create_subprocess_internal(
    const char *cmd,
    const char *cwd,
    char *const argv[],
    char *const envp[],
    int rows,
    int cols,
    int *out_pid
) {
    int ptm = open("/dev/ptmx", O_RDWR | O_CLOEXEC);
    if (ptm < 0) {
        LOGE("open(/dev/ptmx) failed: %s", strerror(errno));
        return -1;
    }

    if (grantpt(ptm) != 0 || unlockpt(ptm) != 0) {
        LOGE("grantpt/unlockpt failed: %s", strerror(errno));
        close(ptm);
        return -1;
    }

    char pts_name[128];
    if (ptsname_r(ptm, pts_name, sizeof(pts_name)) != 0) {
        LOGE("ptsname_r failed: %s", strerror(errno));
        close(ptm);
        return -1;
    }

    struct termios tios;
    if (tcgetattr(ptm, &tios) == 0) {
        tios.c_iflag |= IUTF8;
        tios.c_iflag &= ~(IXON | IXOFF);
        tcsetattr(ptm, TCSANOW, &tios);
    }

    struct winsize ws;
    memset(&ws, 0, sizeof(ws));
    ws.ws_row = (unsigned short)(rows > 0 ? rows : 24);
    ws.ws_col = (unsigned short)(cols > 0 ? cols : 80);
    ioctl(ptm, TIOCSWINSZ, &ws);

    pid_t pid = fork();
    if (pid < 0) {
        LOGE("fork() failed: %s", strerror(errno));
        close(ptm);
        return -1;
    }

    if (pid == 0) {
        // Child process: detach from parent session and attach slave PTY.
        sigset_t signals_to_unblock;
        sigfillset(&signals_to_unblock);
        sigprocmask(SIG_UNBLOCK, &signals_to_unblock, NULL);

        signal(SIGPIPE, SIG_DFL);
        signal(SIGINT, SIG_DFL);
        signal(SIGTERM, SIG_DFL);
        signal(SIGQUIT, SIG_DFL);
        signal(SIGHUP, SIG_DFL);
        signal(SIGCHLD, SIG_DFL);

        close(ptm);
        setsid();

        int pts = open(pts_name, O_RDWR);
        if (pts < 0) {
            _exit(126);
        }

        ioctl(pts, TIOCSCTTY, 0);

        dup2(pts, STDIN_FILENO);
        dup2(pts, STDOUT_FILENO);
        dup2(pts, STDERR_FILENO);
        if (pts > STDERR_FILENO) {
            close(pts);
        }

        long max_fd = sysconf(_SC_OPEN_MAX);
        if (max_fd < 0 || max_fd > 1024) max_fd = 1024;
        for (int fd = 3; fd < (int)max_fd; fd++) {
            close(fd);
        }

        if (cwd && cwd[0] != '\0') {
            if (chdir(cwd) != 0) {
                // Non-fatal: continue in inherited working dir.
            }
        }

        execve(cmd, argv, envp);
        _exit(127);
    }

    *out_pid = (int)pid;
    return ptm;
}

JNIEXPORT jint JNICALL
Java_com_suvo_aiko_terminal_NativePty_createSubprocess(
    JNIEnv *env,
    jclass clazz,
    jstring jcmd,
    jstring jcwd,
    jobjectArray jargs,
    jobjectArray jenvVars,
    jint rows,
    jint cols,
    jintArray jpidOut
) {
    (void)clazz;
    if (!jcmd || !jpidOut || (*env)->GetArrayLength(env, jpidOut) < 1) {
        return -1;
    }

    const char *cmd = (*env)->GetStringUTFChars(env, jcmd, NULL);
    const char *cwd = jcwd ? (*env)->GetStringUTFChars(env, jcwd, NULL) : NULL;

    int argc = 0;
    int envc = 0;
    char **argv = jstring_array_to_c(env, jargs, &argc);
    char **envp = jstring_array_to_c(env, jenvVars, &envc);

    int pid = -1;
    int master_fd = -1;
    if (cmd && argv && envp) {
        master_fd = create_subprocess_internal(cmd, cwd, argv, envp, (int)rows, (int)cols, &pid);
    }

    if (cmd) (*env)->ReleaseStringUTFChars(env, jcmd, cmd);
    if (cwd) (*env)->ReleaseStringUTFChars(env, jcwd, cwd);
    free_string_array(argv, argc);
    free_string_array(envp, envc);

    if (master_fd >= 0) {
        jint pid_val = (jint)pid;
        (*env)->SetIntArrayRegion(env, jpidOut, 0, 1, &pid_val);
    }
    return (jint)master_fd;
}

JNIEXPORT jint JNICALL
Java_com_suvo_aiko_terminal_NativePty_setPtyWindowSize(
    JNIEnv *env,
    jclass clazz,
    jint fd,
    jint rows,
    jint cols
) {
    (void)env;
    (void)clazz;
    if (fd < 0) return -1;
    struct winsize ws;
    memset(&ws, 0, sizeof(ws));
    ws.ws_row = (unsigned short)(rows > 0 ? rows : 24);
    ws.ws_col = (unsigned short)(cols > 0 ? cols : 80);
    return ioctl((int)fd, TIOCSWINSZ, &ws);
}

JNIEXPORT jint JNICALL
Java_com_suvo_aiko_terminal_NativePty_waitFor(
    JNIEnv *env,
    jclass clazz,
    jint pid
) {
    (void)env;
    (void)clazz;
    if (pid <= 0) return -1;
    int status = 0;
    while (waitpid((pid_t)pid, &status, 0) < 0) {
        if (errno != EINTR) return -1;
    }
    if (WIFEXITED(status)) {
        return WEXITSTATUS(status);
    } else if (WIFSIGNALED(status)) {
        return -WTERMSIG(status);
    }
    return 0;
}

JNIEXPORT jint JNICALL
Java_com_suvo_aiko_terminal_NativePty_sendSignal(
    JNIEnv *env,
    jclass clazz,
    jint pid,
    jint sig
) {
    (void)env;
    (void)clazz;
    if (pid <= 0) return -1;
    // Signal the entire foreground process group first, then direct PID fallback.
    int res = kill(-(pid_t)pid, (int)sig);
    if (res != 0) {
        res = kill((pid_t)pid, (int)sig);
    }
    return res;
}

JNIEXPORT jboolean JNICALL
Java_com_suvo_aiko_terminal_NativePty_isProcessAlive(
    JNIEnv *env,
    jclass clazz,
    jint pid
) {
    (void)env;
    (void)clazz;
    if (pid <= 0) return JNI_FALSE;
    return (kill((pid_t)pid, 0) == 0) ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT void JNICALL
Java_com_suvo_aiko_terminal_NativePty_closeFd(
    JNIEnv *env,
    jclass clazz,
    jint fd
) {
    (void)env;
    (void)clazz;
    if (fd >= 0) {
        close((int)fd);
    }
}
