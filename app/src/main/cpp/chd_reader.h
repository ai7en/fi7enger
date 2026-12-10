#ifndef FILENGER_CHD_READER_H
#define FILENGER_CHD_READER_H

#include <stdint.h>
#include "chd_writer.h"

#ifdef __cplusplus
extern "C" {
#endif

enum { CHDR_KIND_ISO = 0, CHDR_KIND_BIN_CUE = 1 };
#define CHDW_ERR_UNSUPPORTED (-7)
#define CHDW_ERR_CORRUPT (-8)

/*
 * Распаковывает CHD. Для образов без дорожек пишет <base>.iso, для CD — <base>.bin + <base>.cue.
 * Возвращает 0 или код ошибки; *kind получает CHDR_KIND_*.
 */
int chdr_extract(const char *chd_path, const char *base_path, int *kind, chdw_progress_fn cb, void *user);

#ifdef __cplusplus
}
#endif
#endif
