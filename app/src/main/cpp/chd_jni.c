#include <jni.h>
#include <stdlib.h>
#include "chd_writer.h"
#include "chd_reader.h"

typedef struct {
    JNIEnv *env;
    jobject listener;
    jmethodID method;
} progress_ctx;

static int on_progress(void *user, uint64_t done, uint64_t total) {
    progress_ctx *c = (progress_ctx *)user;
    jboolean keep_going;
    if (!c->listener) return 1;
    keep_going = (*c->env)->CallBooleanMethod(c->env, c->listener, c->method, (jlong)done, (jlong)total);
    if ((*c->env)->ExceptionCheck(c->env)) return 0;
    return keep_going ? 1 : 0;
}

static int init_ctx(JNIEnv *env, jobject listener, progress_ctx *c) {
    c->env = env; c->listener = listener; c->method = NULL;
    if (listener) {
        jclass cls = (*env)->GetObjectClass(env, listener);
        c->method = (*env)->GetMethodID(env, cls, "onProgress", "(JJ)Z");
        if (!c->method) return -1;
    }
    return 0;
}

JNIEXPORT jint JNICALL
Java_com_ai7en_filenger_core_convert_ChdNative_createDvd(JNIEnv *env, jobject thiz, jstring iso, jstring chd, jobject listener) {
    progress_ctx ctx;
    const char *in, *out;
    int rc;
    (void)thiz;
    if (init_ctx(env, listener, &ctx)) return CHDW_ERR_ARGS;
    in = (*env)->GetStringUTFChars(env, iso, NULL);
    out = (*env)->GetStringUTFChars(env, chd, NULL);
    rc = (in && out) ? chdw_create_dvd(in, out, on_progress, &ctx) : CHDW_ERR_MEMORY;
    if (in) (*env)->ReleaseStringUTFChars(env, iso, in);
    if (out) (*env)->ReleaseStringUTFChars(env, chd, out);
    return rc;
}

JNIEXPORT jint JNICALL
Java_com_ai7en_filenger_core_convert_ChdNative_createCd(JNIEnv *env, jobject thiz, jobjectArray paths, jintArray types,
                                                        jintArray offsets, jintArray counts, jstring chd, jobject listener) {
    progress_ctx ctx;
    jsize n = (*env)->GetArrayLength(env, paths);
    chdw_track *tr;
    const char **cstr;
    jstring *refs;
    jint *ty, *off, *cnt;
    const char *out;
    int rc = CHDW_ERR_MEMORY;
    jsize i;
    (void)thiz;
    if (init_ctx(env, listener, &ctx)) return CHDW_ERR_ARGS;

    tr = (chdw_track *)calloc((size_t)n, sizeof *tr);
    cstr = (const char **)calloc((size_t)n, sizeof *cstr);
    refs = (jstring *)calloc((size_t)n, sizeof *refs);
    ty = (*env)->GetIntArrayElements(env, types, NULL);
    off = (*env)->GetIntArrayElements(env, offsets, NULL);
    cnt = (*env)->GetIntArrayElements(env, counts, NULL);
    out = (*env)->GetStringUTFChars(env, chd, NULL);
    if (tr && cstr && refs && ty && off && cnt && out) {
        for (i = 0; i < n; i++) {
            refs[i] = (jstring)(*env)->GetObjectArrayElement(env, paths, i);
            cstr[i] = (*env)->GetStringUTFChars(env, refs[i], NULL);
            tr[i].path = cstr[i];
            tr[i].type = ty[i];
            tr[i].offset_frames = (uint32_t)off[i];
            tr[i].frame_count = (uint32_t)cnt[i];
        }
        rc = chdw_create_cd(tr, (int)n, out, on_progress, &ctx);
        for (i = 0; i < n; i++) {
            if (cstr[i]) (*env)->ReleaseStringUTFChars(env, refs[i], cstr[i]);
            (*env)->DeleteLocalRef(env, refs[i]);
        }
    }
    if (out) (*env)->ReleaseStringUTFChars(env, chd, out);
    if (ty) (*env)->ReleaseIntArrayElements(env, types, ty, JNI_ABORT);
    if (off) (*env)->ReleaseIntArrayElements(env, offsets, off, JNI_ABORT);
    if (cnt) (*env)->ReleaseIntArrayElements(env, counts, cnt, JNI_ABORT);
    free(tr); free(cstr); free(refs);
    return rc;
}

JNIEXPORT jint JNICALL
Java_com_ai7en_filenger_core_convert_ChdNative_extract(JNIEnv *env, jobject thiz, jstring chd, jstring base, jintArray kind, jobject listener) {
    progress_ctx ctx;
    const char *in, *out;
    int rc, k = 0;
    (void)thiz;
    if (init_ctx(env, listener, &ctx)) return CHDW_ERR_ARGS;
    in = (*env)->GetStringUTFChars(env, chd, NULL);
    out = (*env)->GetStringUTFChars(env, base, NULL);
    rc = (in && out) ? chdr_extract(in, out, &k, on_progress, &ctx) : CHDW_ERR_MEMORY;
    if (in) (*env)->ReleaseStringUTFChars(env, chd, in);
    if (out) (*env)->ReleaseStringUTFChars(env, base, out);
    (*env)->SetIntArrayRegion(env, kind, 0, 1, &k);
    return rc;
}
