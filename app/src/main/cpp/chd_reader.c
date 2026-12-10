#define _FILE_OFFSET_BITS 64
#define _POSIX_C_SOURCE 200809L
#include "chd_reader.h"

#include <libchdr/chd.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>

#define CD_FRAME 2448
#define CD_MAIN 2352

typedef struct {
    int number;
    char type[32];
    char pgtype[32];
    uint32_t frames, pregap, postgap;
    uint32_t datasize;   /* сколько байт кадра идёт в BIN */
    const char *cue;     /* тип в CUE */
    int audio;
} track_info;

static int type_info(const char *t, uint32_t *size, const char **cue, int *audio) {
    *audio = 0;
    if (!strcmp(t, "MODE1")) { *size = 2048; *cue = "MODE1/2048"; }
    else if (!strcmp(t, "MODE1_RAW")) { *size = 2352; *cue = "MODE1/2352"; }
    else if (!strcmp(t, "MODE2")) { *size = 2336; *cue = "MODE2/2336"; }
    else if (!strcmp(t, "MODE2_FORM1")) { *size = 2048; *cue = "MODE2/2048"; }
    else if (!strcmp(t, "MODE2_FORM2")) { *size = 2324; *cue = "MODE2/2324"; }
    else if (!strcmp(t, "MODE2_FORM_MIX")) { *size = 2336; *cue = "MODE2/2336"; }
    else if (!strcmp(t, "MODE2_RAW")) { *size = 2352; *cue = "MODE2/2352"; }
    else if (!strcmp(t, "AUDIO")) { *size = 2352; *cue = "AUDIO"; *audio = 1; }
    else return -1;
    return 0;
}

static void msf(char *out, uint32_t frames) {
    sprintf(out, "%02u:%02u:%02u", frames / (75 * 60), (frames / 75) % 60, frames % 75);
}

static int map_err(chd_error e) {
    switch (e) {
    case CHDERR_NONE: return CHDW_OK;
    case CHDERR_OUT_OF_MEMORY: return CHDW_ERR_MEMORY;
    case CHDERR_FILE_NOT_FOUND: case CHDERR_READ_ERROR: case CHDERR_WRITE_ERROR: return CHDW_ERR_IO;
    case CHDERR_UNSUPPORTED_VERSION: case CHDERR_UNSUPPORTED_FORMAT: case CHDERR_CODEC_ERROR: return CHDW_ERR_UNSUPPORTED;
    case CHDERR_REQUIRES_PARENT: return CHDW_ERR_UNSUPPORTED;
    default: return CHDW_ERR_CORRUPT;
    }
}

int chdr_extract(const char *chd_path, const char *base_path, int *kind, chdw_progress_fn cb, void *user) {
    chd_file *f = NULL;
    const chd_header *h;
    chd_error e;
    track_info tracks[99];
    int ntracks = 0, rc = CHDW_OK, i;
    char meta[512];
    uint32_t len;
    uint8_t *hunk = NULL;
    char path_a[4096], path_b[4096];
    FILE *out = NULL, *cue = NULL;
    int made_a = 0, made_b = 0;

    if (!chd_path || !base_path || !kind) return CHDW_ERR_ARGS;
    e = chd_open(chd_path, CHD_OPEN_READ, NULL, &f);
    if (e != CHDERR_NONE) return map_err(e);
    h = chd_get_header(f);
    if (!h || h->hunkbytes == 0) { rc = CHDW_ERR_CORRUPT; goto done; }

    for (i = 0; i < 400 && ntracks < 99; i++) {
        track_info *t = &tracks[ntracks];
        uint32_t tag;
        char sub[32], pgsub[32];
        int n;
        memset(t, 0, sizeof *t);
        e = chd_get_metadata(f, CHDMETATAG_WILDCARD, i, meta, sizeof meta - 1, &len, &tag, NULL);
        if (e != CHDERR_NONE) break;
        meta[sizeof meta - 1] = 0;
        if (tag == GDROM_TRACK_METADATA_TAG || tag == GDROM_OLD_METADATA_TAG) { rc = CHDW_ERR_UNSUPPORTED; goto done; } /* GD-ROM (Dreamcast) */
        if (tag == CDROM_TRACK_METADATA2_TAG) {
            n = sscanf(meta, "TRACK:%d TYPE:%31s SUBTYPE:%31s FRAMES:%u PREGAP:%u PGTYPE:%31s PGSUB:%31s POSTGAP:%u",
                       &t->number, t->type, sub, &t->frames, &t->pregap, t->pgtype, pgsub, &t->postgap);
            if (n < 4) { rc = CHDW_ERR_CORRUPT; goto done; }
        } else if (tag == CDROM_TRACK_METADATA_TAG) {
            n = sscanf(meta, "TRACK:%d TYPE:%31s SUBTYPE:%31s FRAMES:%u", &t->number, t->type, sub, &t->frames);
            if (n < 4) { rc = CHDW_ERR_CORRUPT; goto done; }
        } else continue;
        if (type_info(t->type, &t->datasize, &t->cue, &t->audio)) { rc = CHDW_ERR_UNSUPPORTED; goto done; }
        ntracks++;
    }

    if (ntracks == 0) {
        /* DVD / UMD / жёсткий диск: просто сырые данные. */
        uint64_t left = h->logicalbytes, done_bytes = 0;
        uint32_t k;
        *kind = CHDR_KIND_ISO;
        snprintf(path_a, sizeof path_a, "%s.iso", base_path);
        out = fopen(path_a, "wb"); made_a = 1;
        if (!out) { rc = CHDW_ERR_IO; goto done; }
        hunk = (uint8_t *)malloc(h->hunkbytes);
        if (!hunk) { rc = CHDW_ERR_MEMORY; goto done; }
        for (k = 0; k < h->hunkcount && left > 0; k++) {
            size_t n = h->hunkbytes < left ? h->hunkbytes : (size_t)left;
            e = chd_read(f, k, hunk);
            if (e != CHDERR_NONE) { rc = map_err(e); goto done; }
            if (fwrite(hunk, 1, n, out) != n) { rc = CHDW_ERR_IO; goto done; }
            left -= n; done_bytes += n;
            if (cb && !cb(user, done_bytes, h->logicalbytes)) { rc = CHDW_ERR_CANCELLED; goto done; }
        }
    } else {
        uint32_t frames_per_hunk, frame = 0, cur = 0xffffffffu;
        uint64_t written = 0, total_frames = (uint64_t)h->logicalbytes / CD_FRAME;
        char a[16], b[16];
        int t;
        if (h->unitbytes != CD_FRAME || h->hunkbytes % CD_FRAME) { rc = CHDW_ERR_UNSUPPORTED; goto done; }
        frames_per_hunk = h->hunkbytes / CD_FRAME;
        *kind = CHDR_KIND_BIN_CUE;
        snprintf(path_a, sizeof path_a, "%s.bin", base_path);
        snprintf(path_b, sizeof path_b, "%s.cue", base_path);
        out = fopen(path_a, "wb"); made_a = 1;
        cue = fopen(path_b, "wb"); made_b = 1;
        if (!out || !cue) { rc = CHDW_ERR_IO; goto done; }
        hunk = (uint8_t *)malloc(h->hunkbytes);
        if (!hunk) { rc = CHDW_ERR_MEMORY; goto done; }

        {
            const char *slash = strrchr(base_path, '/');
            const char *name = slash ? slash + 1 : base_path;
            uint32_t pos = 0; /* позиция в BIN, в кадрах */
            uint8_t line[CD_MAIN];
            for (t = 0; t < ntracks; t++) {
                track_info *tr = &tracks[t];
                uint32_t padded = (tr->frames + 3) / 4 * 4, k;
                int virtual_pregap = tr->pregap > 0 && tr->pgtype[0] != 'V';
                int inline_pregap = tr->pregap > 0 && tr->pgtype[0] == 'V' && tr->pregap <= tr->frames;
                if (t == 0) fprintf(cue, "FILE \"%s.bin\" BINARY\r\n", name);
                fprintf(cue, "  TRACK %02d %s\r\n", tr->number, tr->cue);
                if (virtual_pregap) { msf(a, tr->pregap); fprintf(cue, "    PREGAP %s\r\n", a); }
                if (inline_pregap) {
                    msf(a, pos); msf(b, pos + tr->pregap);
                    fprintf(cue, "    INDEX 00 %s\r\n    INDEX 01 %s\r\n", a, b);
                } else {
                    msf(a, pos); fprintf(cue, "    INDEX 01 %s\r\n", a);
                }
                for (k = 0; k < tr->frames; k++, frame++) {
                    uint32_t hn = frame / frames_per_hunk;
                    const uint8_t *src;
                    if (hn != cur) {
                        e = chd_read(f, hn, hunk);
                        if (e != CHDERR_NONE) { rc = map_err(e); goto done; }
                        cur = hn;
                    }
                    src = hunk + (size_t)(frame % frames_per_hunk) * CD_FRAME;
                    if (tr->audio) { /* в CHD аудио хранится big-endian */
                        uint32_t j;
                        for (j = 0; j < CD_MAIN; j += 2) { line[j] = src[j + 1]; line[j + 1] = src[j]; }
                        src = line;
                    }
                    if (fwrite(src, 1, tr->datasize, out) != tr->datasize) { rc = CHDW_ERR_IO; goto done; }
                    written++;
                    if (cb && (written & 255) == 0 && !cb(user, written, total_frames)) { rc = CHDW_ERR_CANCELLED; goto done; }
                }
                frame += padded - tr->frames;
                pos += tr->frames;
            }
            if (cb) cb(user, total_frames, total_frames);
        }
    }
done:
    if (out && fclose(out) != 0 && rc == CHDW_OK) rc = CHDW_ERR_IO;
    out = NULL;
    if (cue && fclose(cue) != 0 && rc == CHDW_OK) rc = CHDW_ERR_IO;
    if (rc != CHDW_OK) {
        if (made_a) remove(path_a);
        if (made_b) remove(path_b);
    }
    free(hunk);
    if (f) chd_close(f);
    return rc;
}
