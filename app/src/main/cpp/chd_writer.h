#ifndef FILENGER_CHD_WRITER_H
#define FILENGER_CHD_WRITER_H

#include <stdint.h>

#ifdef __cplusplus
extern "C" {
#endif

/* Прогресс: вернуть 0, чтобы отменить. */
typedef int (*chdw_progress_fn)(void *user, uint64_t done, uint64_t total);

enum {
    CHDW_OK = 0,
    CHDW_ERR_IO = -1,
    CHDW_ERR_ARGS = -2,
    CHDW_ERR_MEMORY = -3,
    CHDW_ERR_ZLIB = -4,
    CHDW_ERR_CANCELLED = -5,
    CHDW_ERR_FORMAT = -6
};

enum { CHDW_TRACK_AUDIO = 0, CHDW_TRACK_MODE1_RAW = 1, CHDW_TRACK_MODE2_RAW = 2 };

typedef struct {
    const char *path; /* файл с секторами по 2352 байта */
    int type;         /* CHDW_TRACK_* */
    uint32_t offset_frames; /* с какого кадра файла начинается дорожка */
    uint32_t frame_count;   /* сколько кадров; 0 — до конца файла */
} chdw_track;

/* ISO (размер кратен 2048) -> CHD v5, кодек zlib. */
int chdw_create_dvd(const char *iso_path, const char *chd_path, chdw_progress_fn cb, void *user);

/* Набор дорожек по 2352 байта -> CD CHD v5, кодек cdzl (zlib). */
int chdw_create_cd(const chdw_track *tracks, int count, const char *chd_path, chdw_progress_fn cb, void *user);

#ifdef __cplusplus
}
#endif
#endif
