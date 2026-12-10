#define _FILE_OFFSET_BITS 64
#define _POSIX_C_SOURCE 200809L
#include "chd_writer.h"

#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <zlib.h>
#include <libchdr/cdrom.h>

#define HEADER_SIZE 124
#define CD_FRAME 2448
#define CD_MAIN 2352
#define CD_SUB 96
#define DVD_UNIT 2048
#define DVD_HUNK (DVD_UNIT * 8)

#define TAG(a, b, c, d) (((uint32_t)(a) << 24) | ((uint32_t)(b) << 16) | ((uint32_t)(c) << 8) | (uint32_t)(d))
#define CODEC_ZLIB TAG('z', 'l', 'i', 'b')
#define CODEC_CDZL TAG('c', 'd', 'z', 'l')

#define COMP_TYPE_0 0
#define COMP_NONE 4
#define COMP_SELF 5

/* ---------- SHA-1 ---------- */
typedef struct { uint32_t h[5]; uint64_t len; uint8_t buf[64]; uint32_t used; } sha1_ctx;

static uint32_t rol(uint32_t v, int n) { return (v << n) | (v >> (32 - n)); }

static void sha1_block(sha1_ctx *c, const uint8_t *p) {
    uint32_t w[80], a, b, cc, d, e, f, k, t;
    int i;
    for (i = 0; i < 16; i++) w[i] = ((uint32_t)p[i * 4] << 24) | ((uint32_t)p[i * 4 + 1] << 16) | ((uint32_t)p[i * 4 + 2] << 8) | p[i * 4 + 3];
    for (i = 16; i < 80; i++) w[i] = rol(w[i - 3] ^ w[i - 8] ^ w[i - 14] ^ w[i - 16], 1);
    a = c->h[0]; b = c->h[1]; cc = c->h[2]; d = c->h[3]; e = c->h[4];
    for (i = 0; i < 80; i++) {
        if (i < 20) { f = (b & cc) | (~b & d); k = 0x5A827999; }
        else if (i < 40) { f = b ^ cc ^ d; k = 0x6ED9EBA1; }
        else if (i < 60) { f = (b & cc) | (b & d) | (cc & d); k = 0x8F1BBCDC; }
        else { f = b ^ cc ^ d; k = 0xCA62C1D6; }
        t = rol(a, 5) + f + e + k + w[i];
        e = d; d = cc; cc = rol(b, 30); b = a; a = t;
    }
    c->h[0] += a; c->h[1] += b; c->h[2] += cc; c->h[3] += d; c->h[4] += e;
}

static void sha1_init(sha1_ctx *c) {
    c->h[0] = 0x67452301; c->h[1] = 0xEFCDAB89; c->h[2] = 0x98BADCFE; c->h[3] = 0x10325476; c->h[4] = 0xC3D2E1F0;
    c->len = 0; c->used = 0;
}

static void sha1_update(sha1_ctx *c, const void *data, size_t n) {
    const uint8_t *p = (const uint8_t *)data;
    c->len += n;
    while (n > 0) {
        size_t take = 64 - c->used;
        if (take > n) take = n;
        memcpy(c->buf + c->used, p, take);
        c->used += (uint32_t)take; p += take; n -= take;
        if (c->used == 64) { sha1_block(c, c->buf); c->used = 0; }
    }
}

static void sha1_final(sha1_ctx *c, uint8_t out[20]) {
    uint64_t bits = c->len * 8;
    uint8_t pad = 0x80;
    int i;
    sha1_update(c, &pad, 1);
    pad = 0;
    while (c->used != 56) sha1_update(c, &pad, 1);
    for (i = 7; i >= 0; i--) { uint8_t b = (uint8_t)(bits >> (i * 8)); sha1_update(c, &b, 1); }
    for (i = 0; i < 5; i++) { out[i * 4] = (uint8_t)(c->h[i] >> 24); out[i * 4 + 1] = (uint8_t)(c->h[i] >> 16); out[i * 4 + 2] = (uint8_t)(c->h[i] >> 8); out[i * 4 + 3] = (uint8_t)c->h[i]; }
}

/* ---------- CRC-16 (CCITT, как в CHD) ---------- */
static uint16_t crc16(const uint8_t *p, size_t n) {
    uint16_t crc = 0xffff;
    while (n--) {
        int i;
        crc ^= (uint16_t)(*p++) << 8;
        for (i = 0; i < 8; i++) crc = (crc & 0x8000) ? (uint16_t)((crc << 1) ^ 0x1021) : (uint16_t)(crc << 1);
    }
    return crc;
}

/* ---------- big-endian ---------- */
static void put32(uint8_t *p, uint32_t v) { p[0] = v >> 24; p[1] = v >> 16; p[2] = v >> 8; p[3] = v; }
static void put48(uint8_t *p, uint64_t v) { int i; for (i = 0; i < 6; i++) p[i] = (uint8_t)(v >> (40 - 8 * i)); }
static void put64(uint8_t *p, uint64_t v) { int i; for (i = 0; i < 8; i++) p[i] = (uint8_t)(v >> (56 - 8 * i)); }

/* ---------- raw deflate ---------- */
typedef struct { z_stream zs; int ok; } deflater;

static int deflater_init(deflater *d) {
    memset(&d->zs, 0, sizeof d->zs);
    d->ok = deflateInit2(&d->zs, 9, Z_DEFLATED, -15, 9, Z_DEFAULT_STRATEGY) == Z_OK;
    return d->ok ? 0 : -1;
}

/* Возвращает размер или -1, если не уместилось в cap. */
static long deflate_buf(deflater *d, const uint8_t *src, size_t n, uint8_t *dst, size_t cap) {
    int r;
    deflateReset(&d->zs);
    d->zs.next_in = (Bytef *)src; d->zs.avail_in = (uInt)n;
    d->zs.next_out = dst; d->zs.avail_out = (uInt)cap;
    r = deflate(&d->zs, Z_FINISH);
    if (r != Z_STREAM_END) return -1;
    return (long)d->zs.total_out;
}

/* ---------- сам писатель ---------- */
typedef struct { uint8_t tag[4]; uint8_t sha[20]; } meta_hash;

typedef struct {
    FILE *out;
    uint32_t codec;
    uint32_t hunkbytes, unitbytes;
    uint64_t logicalbytes;
    uint32_t hunkcount;
    uint8_t *types;
    uint32_t *lens;
    uint16_t *crcs;
    uint64_t firstoffs, curoffs;
    sha1_ctx raw;
    uint64_t rawleft;
    uint8_t *hashes;   /* SHA-1 каждого блока, для поиска одинаковых */
    uint32_t *table;   /* хэш-таблица: номер блока + 1 */
    uint32_t table_mask;
} writer;

typedef struct { uint8_t tag[4]; uint32_t len; uint8_t *data; } meta_entry;

static int cmp_meta(const void *a, const void *b) { return memcmp(a, b, 24); }

static uint32_t bits_for(uint64_t v) { uint32_t n = 0; while (v) { n++; v >>= 1; } return n ? n : 1; }

/* Битовый писатель, старший бит первым. */
typedef struct { uint8_t *buf; size_t cap, pos; uint32_t acc; int nacc; } bitw;

static int bw_put(bitw *b, uint32_t value, int bits) {
    int i;
    for (i = bits - 1; i >= 0; i--) {
        b->acc = (b->acc << 1) | ((value >> i) & 1);
        if (++b->nacc == 8) {
            if (b->pos >= b->cap) return -1;
            b->buf[b->pos++] = (uint8_t)b->acc; b->acc = 0; b->nacc = 0;
        }
    }
    return 0;
}

static int bw_flush(bitw *b) {
    while (b->nacc != 0) if (bw_put(b, 0, 1)) return -1;
    return 0;
}

static int emit_hunk_raw(writer *w, const uint8_t *hunk, uint32_t idx, size_t hashbytes) {
    (void)idx;
    if (w->rawleft) {
        size_t n = hashbytes < w->rawleft ? hashbytes : (size_t)w->rawleft;
        sha1_update(&w->raw, hunk, n);
        w->rawleft -= n;
    }
    return 0;
}

/* Ищет блок с теми же данными. Возвращает его номер или -1 (тогда блок запоминается как новый). */
static long dedup_find(writer *w, uint32_t idx, const uint8_t *hunk) {
    sha1_ctx c;
    uint8_t *h = w->hashes + (size_t)idx * 20;
    uint32_t slot;
    sha1_init(&c); sha1_update(&c, hunk, w->hunkbytes); sha1_final(&c, h);
    slot = ((uint32_t)h[0] | ((uint32_t)h[1] << 8) | ((uint32_t)h[2] << 16) | ((uint32_t)h[3] << 24)) & w->table_mask;
    for (;;) {
        uint32_t e = w->table[slot];
        if (e == 0) { w->table[slot] = idx + 1; return -1; }
        if (memcmp(w->hashes + (size_t)(e - 1) * 20, h, 20) == 0) return (long)(e - 1);
        slot = (slot + 1) & w->table_mask;
    }
}

static void store_self(writer *w, uint32_t idx, uint32_t ref) {
    w->types[idx] = COMP_SELF; w->lens[idx] = ref; w->crcs[idx] = 0;
}

static int store_hunk(writer *w, uint32_t idx, const uint8_t *hunk, const uint8_t *comp, long complen) {
    w->crcs[idx] = crc16(hunk, w->hunkbytes);
    if (comp && complen > 0 && (uint32_t)complen < w->hunkbytes) {
        w->types[idx] = COMP_TYPE_0; w->lens[idx] = (uint32_t)complen;
        if (fwrite(comp, 1, (size_t)complen, w->out) != (size_t)complen) return CHDW_ERR_IO;
        w->curoffs += (uint64_t)complen;
    } else {
        w->types[idx] = COMP_NONE; w->lens[idx] = w->hunkbytes;
        if (fwrite(hunk, 1, w->hunkbytes, w->out) != w->hunkbytes) return CHDW_ERR_IO;
        w->curoffs += w->hunkbytes;
    }
    return CHDW_OK;
}

/* Дописывает карту и заголовок. metas — метаданные, уже записанные сразу после заголовка. */
static int finish(writer *w, const meta_entry *metas, int nmeta, uint64_t meta_off) {
    uint32_t i, maxlen = 0;
    uint8_t hdr[HEADER_SIZE];
    uint8_t maphdr[16];
    uint8_t *rawmap = NULL, *mapbits = NULL;
    size_t mapcap;
    bitw bw;
    uint64_t mapoff;
    uint32_t lengthbits, selfbits, parentbits;
    uint8_t rawsha[20], combined[20];
    int rc = CHDW_ERR_MEMORY;

    for (i = 0; i < w->hunkcount; i++) if (w->types[i] == COMP_TYPE_0 && w->lens[i] > maxlen) maxlen = w->lens[i];
    (void)0;
    lengthbits = bits_for(maxlen);
    selfbits = bits_for(w->hunkcount);
    parentbits = bits_for(w->logicalbytes / w->unitbytes);

    rawmap = (uint8_t *)malloc((size_t)w->hunkcount * 12);
    mapcap = 16 + (size_t)w->hunkcount * (4 + 16 + (lengthbits > selfbits ? lengthbits : selfbits) + 8) / 8 + 64;
    mapbits = (uint8_t *)malloc(mapcap);
    if (!rawmap || !mapbits) goto done;

    {
        uint64_t off = w->firstoffs;
        for (i = 0; i < w->hunkcount; i++) {
            uint8_t *e = rawmap + (size_t)i * 12;
            e[0] = w->types[i];
            if (w->types[i] == COMP_SELF) { /* ссылка на другой блок: длины и CRC нет, в смещении — номер блока */
                e[1] = e[2] = e[3] = 0;
                put48(e + 4, w->lens[i]);
                e[10] = e[11] = 0;
                continue;
            }
            e[1] = (uint8_t)(w->lens[i] >> 16); e[2] = (uint8_t)(w->lens[i] >> 8); e[3] = (uint8_t)w->lens[i];
            put48(e + 4, off);
            e[10] = (uint8_t)(w->crcs[i] >> 8); e[11] = (uint8_t)w->crcs[i];
            off += w->lens[i];
        }
    }

    memset(&bw, 0, sizeof bw);
    bw.buf = mapbits; bw.cap = mapcap;
    rc = CHDW_ERR_FORMAT;
    /* Дерево Хаффмана для 16 символов: все коды по 4 бита (простое равномерное кодирование). */
    for (i = 0; i < 16; i++) if (bw_put(&bw, 4, 4)) goto done;
    for (i = 0; i < w->hunkcount; i++) if (bw_put(&bw, w->types[i], 4)) goto done;
    for (i = 0; i < w->hunkcount; i++) {
        if (w->types[i] == COMP_TYPE_0) {
            if (bw_put(&bw, w->lens[i], (int)lengthbits) || bw_put(&bw, w->crcs[i], 16)) goto done;
        } else if (w->types[i] == COMP_SELF) {
            if (bw_put(&bw, w->lens[i], (int)selfbits)) goto done;
        } else {
            if (bw_put(&bw, w->crcs[i], 16)) goto done;
        }
    }
    if (bw_flush(&bw)) goto done;

    mapoff = (uint64_t)ftello(w->out);
    put32(maphdr, (uint32_t)bw.pos);
    put48(maphdr + 4, w->firstoffs);
    maphdr[10] = (uint8_t)(crc16(rawmap, (size_t)w->hunkcount * 12) >> 8);
    maphdr[11] = (uint8_t)crc16(rawmap, (size_t)w->hunkcount * 12);
    maphdr[12] = (uint8_t)lengthbits; maphdr[13] = (uint8_t)selfbits; maphdr[14] = (uint8_t)parentbits; maphdr[15] = 0;
    rc = CHDW_ERR_IO;
    if (fwrite(maphdr, 1, 16, w->out) != 16 || fwrite(mapbits, 1, bw.pos, w->out) != bw.pos) goto done;

    /* SHA-1: сырые данные, затем «сырые + хэши метаданных». */
    sha1_final(&w->raw, rawsha);
    {
        meta_hash *mh = (meta_hash *)calloc((size_t)(nmeta ? nmeta : 1), sizeof(meta_hash));
        sha1_ctx all;
        int k;
        if (!mh) { rc = CHDW_ERR_MEMORY; goto done; }
        for (k = 0; k < nmeta; k++) {
            sha1_ctx m; sha1_init(&m); sha1_update(&m, metas[k].data, metas[k].len);
            memcpy(mh[k].tag, metas[k].tag, 4); sha1_final(&m, mh[k].sha);
        }
        qsort(mh, (size_t)nmeta, sizeof(meta_hash), cmp_meta);
        sha1_init(&all); sha1_update(&all, rawsha, 20);
        for (k = 0; k < nmeta; k++) sha1_update(&all, &mh[k], 24);
        sha1_final(&all, combined);
        free(mh);
    }

    memset(hdr, 0, sizeof hdr);
    memcpy(hdr, "MComprHD", 8);
    put32(hdr + 8, HEADER_SIZE);
    put32(hdr + 12, 5);
    put32(hdr + 16, w->codec);
    put64(hdr + 32, w->logicalbytes);
    put64(hdr + 40, mapoff);
    put64(hdr + 48, meta_off);
    put32(hdr + 56, w->hunkbytes);
    put32(hdr + 60, w->unitbytes);
    memcpy(hdr + 64, rawsha, 20);
    memcpy(hdr + 84, combined, 20);
    if (fseeko(w->out, 0, SEEK_SET) != 0 || fwrite(hdr, 1, HEADER_SIZE, w->out) != HEADER_SIZE) goto done;
    rc = CHDW_OK;
done:
    free(rawmap); free(mapbits);
    return rc;
}

static int write_metadata(FILE *out, const meta_entry *metas, int n, uint64_t *meta_off) {
    int i;
    uint64_t pos = HEADER_SIZE;
    *meta_off = n ? pos : 0;
    for (i = 0; i < n; i++) {
        uint8_t h[16];
        uint64_t next = (i + 1 < n) ? pos + 16 + metas[i].len : 0;
        memcpy(h, metas[i].tag, 4);
        h[4] = 0x01; /* CHD_MDFLAGS_CHECKSUM */
        h[5] = (uint8_t)(metas[i].len >> 16); h[6] = (uint8_t)(metas[i].len >> 8); h[7] = (uint8_t)metas[i].len;
        put64(h + 8, next);
        if (fwrite(h, 1, 16, out) != 16 || fwrite(metas[i].data, 1, metas[i].len, out) != metas[i].len) return CHDW_ERR_IO;
        pos += 16 + metas[i].len;
    }
    return CHDW_OK;
}

static int writer_open(writer *w, const char *path, uint32_t codec, uint32_t hunkbytes, uint32_t unitbytes,
                       uint64_t logical, const meta_entry *metas, int nmeta, uint64_t *meta_off) {
    uint8_t zero[HEADER_SIZE];
    memset(w, 0, sizeof *w);
    w->codec = codec; w->hunkbytes = hunkbytes; w->unitbytes = unitbytes; w->logicalbytes = logical;
    w->hunkcount = (uint32_t)((logical + hunkbytes - 1) / hunkbytes);
    w->types = (uint8_t *)malloc(w->hunkcount);
    w->lens = (uint32_t *)malloc((size_t)w->hunkcount * 4);
    w->crcs = (uint16_t *)malloc((size_t)w->hunkcount * 2);
    {
        uint32_t size = 16;
        while (size < w->hunkcount * 2u) size <<= 1;
        w->table_mask = size - 1;
        w->table = (uint32_t *)calloc(size, 4);
        w->hashes = (uint8_t *)malloc((size_t)w->hunkcount * 20);
    }
    if (!w->types || !w->lens || !w->crcs || !w->table || !w->hashes) return CHDW_ERR_MEMORY;
    w->out = fopen(path, "wb");
    if (!w->out) return CHDW_ERR_IO;
    memset(zero, 0, sizeof zero);
    if (fwrite(zero, 1, HEADER_SIZE, w->out) != HEADER_SIZE) return CHDW_ERR_IO;
    if (write_metadata(w->out, metas, nmeta, meta_off) != CHDW_OK) return CHDW_ERR_IO;
    w->firstoffs = w->curoffs = (uint64_t)ftello(w->out);
    sha1_init(&w->raw);
    w->rawleft = logical;
    return CHDW_OK;
}

static void writer_close(writer *w) {
    if (w->out) fclose(w->out);
    free(w->types); free(w->lens); free(w->crcs); free(w->table); free(w->hashes);
}

/* ---------- DVD / ISO ---------- */
int chdw_create_dvd(const char *iso_path, const char *chd_path, chdw_progress_fn cb, void *user) {
    FILE *in = NULL;
    writer w;
    deflater df; int df_ok = 0;
    uint8_t *hunk = NULL, *comp = NULL;
    uint64_t size, done = 0, meta_off = 0;
    meta_entry m;
    uint32_t i;
    int rc;

    if (!iso_path || !chd_path) return CHDW_ERR_ARGS;
    memset(&w, 0, sizeof w);
    in = fopen(iso_path, "rb");
    if (!in) return CHDW_ERR_IO;
    fseeko(in, 0, SEEK_END); size = (uint64_t)ftello(in); fseeko(in, 0, SEEK_SET);
    if (size == 0 || size % DVD_UNIT != 0) { fclose(in); return CHDW_ERR_FORMAT; }

    m.len = 0; m.data = (uint8_t *)""; memcpy(m.tag, "DVD ", 4);
    rc = writer_open(&w, chd_path, CODEC_ZLIB, DVD_HUNK, DVD_UNIT, size, &m, 1, &meta_off);
    if (rc != CHDW_OK) goto done;
    if (deflater_init(&df)) { rc = CHDW_ERR_ZLIB; goto done; }
    df_ok = 1;
    hunk = (uint8_t *)malloc(DVD_HUNK);
    comp = (uint8_t *)malloc(DVD_HUNK + 1024);
    if (!hunk || !comp) { rc = CHDW_ERR_MEMORY; goto done; }

    for (i = 0; i < w.hunkcount; i++) {
        size_t want = DVD_HUNK, got;
        long clen;
        memset(hunk, 0, DVD_HUNK);
        if (size - done < want) want = (size_t)(size - done);
        got = fread(hunk, 1, want, in);
        if (got != want) { rc = CHDW_ERR_IO; goto done; }
        emit_hunk_raw(&w, hunk, i, want);
        {
            long same = dedup_find(&w, i, hunk);
            if (same >= 0) {
                store_self(&w, i, (uint32_t)same);
            } else {
                clen = deflate_buf(&df, hunk, DVD_HUNK, comp, DVD_HUNK + 1024);
                rc = store_hunk(&w, i, hunk, clen > 0 ? comp : NULL, clen);
                if (rc != CHDW_OK) goto done;
            }
        }
        done += want;
        if (cb && !cb(user, done, size)) { rc = CHDW_ERR_CANCELLED; goto done; }
    }
    rc = finish(&w, &m, 1, meta_off);
done:
    if (df_ok) deflateEnd(&df.zs);
    free(hunk); free(comp);
    if (in) fclose(in);
    writer_close(&w);
    if (rc != CHDW_OK) remove(chd_path);
    return rc;
}

/* ---------- CD ---------- */
typedef struct { FILE *f; int type; uint32_t frames, padded; uint64_t start; } cdtrack;

static const char *type_name(int t) {
    return t == CHDW_TRACK_AUDIO ? "AUDIO" : t == CHDW_TRACK_MODE1_RAW ? "MODE1_RAW" : "MODE2_RAW";
}

int chdw_create_cd(const chdw_track *tracks, int count, const char *chd_path, chdw_progress_fn cb, void *user) {
    cdtrack *tr = NULL;
    meta_entry *metas = NULL;
    writer w;
    deflater df; int df_ok = 0;
    uint8_t *hunk = NULL, *base = NULL, *sub = NULL, *cbase = NULL, *csub = NULL, *comp = NULL;
    uint64_t total_frames = 0, frame_no = 0, meta_off = 0;
    uint32_t i;
    uint8_t ecc_bits;
    static const uint8_t sync_header[12] = {0x00, 0xff, 0xff, 0xff, 0xff, 0xff, 0xff, 0xff, 0xff, 0xff, 0xff, 0x00};
    int t, rc = CHDW_OK, opened = 0, nmeta = 0;
    const size_t base_bytes = (size_t)CD_FRAMES_PER_HUNK * CD_MAIN;
    const size_t sub_bytes = (size_t)CD_FRAMES_PER_HUNK * CD_SUB;
    const size_t hunk_bytes = (size_t)CD_FRAMES_PER_HUNK * CD_FRAME;

    if (!tracks || count < 1 || count > 99 || !chd_path) return CHDW_ERR_ARGS;
    memset(&w, 0, sizeof w);
    tr = (cdtrack *)calloc((size_t)count, sizeof *tr);
    metas = (meta_entry *)calloc((size_t)count, sizeof *metas);
    if (!tr || !metas) { rc = CHDW_ERR_MEMORY; goto done; }

    for (t = 0; t < count; t++) {
        uint64_t sz;
        char line[160];
        tr[t].type = tracks[t].type;
        tr[t].f = fopen(tracks[t].path, "rb");
        if (!tr[t].f) { rc = CHDW_ERR_IO; goto done; }
        fseeko(tr[t].f, 0, SEEK_END); sz = (uint64_t)ftello(tr[t].f); fseeko(tr[t].f, 0, SEEK_SET);
        if (sz == 0 || sz % CD_MAIN != 0) { rc = CHDW_ERR_FORMAT; goto done; }
        {
            uint64_t avail = sz / CD_MAIN;
            uint64_t off = tracks[t].offset_frames;
            uint64_t cnt = tracks[t].frame_count;
            if (off >= avail) { rc = CHDW_ERR_FORMAT; goto done; }
            if (cnt == 0) cnt = avail - off;
            if (off + cnt > avail) { rc = CHDW_ERR_FORMAT; goto done; }
            if (fseeko(tr[t].f, (off_t)(off * CD_MAIN), SEEK_SET) != 0) { rc = CHDW_ERR_IO; goto done; }
            tr[t].frames = (uint32_t)cnt;
        }
        tr[t].padded = (tr[t].frames + CD_TRACK_PADDING - 1) / CD_TRACK_PADDING * CD_TRACK_PADDING;
        tr[t].start = total_frames;
        total_frames += tr[t].padded;

        snprintf(line, sizeof line, "TRACK:%d TYPE:%s SUBTYPE:NONE FRAMES:%u PREGAP:0 PGTYPE:MODE1 PGSUB:NONE POSTGAP:0",
                 t + 1, type_name(tr[t].type), tr[t].frames);
        metas[t].len = (uint32_t)strlen(line) + 1;
        metas[t].data = (uint8_t *)malloc(metas[t].len);
        if (!metas[t].data) { rc = CHDW_ERR_MEMORY; goto done; }
        memcpy(metas[t].data, line, metas[t].len);
        memcpy(metas[t].tag, "CHT2", 4);
        nmeta++;
    }

    rc = writer_open(&w, chd_path, CODEC_CDZL, (uint32_t)hunk_bytes, CD_FRAME, total_frames * CD_FRAME, metas, nmeta, &meta_off);
    opened = 1;
    if (rc != CHDW_OK) goto done;
    if (deflater_init(&df)) { rc = CHDW_ERR_ZLIB; goto done; }
    df_ok = 1;

    hunk = (uint8_t *)malloc(hunk_bytes);
    base = (uint8_t *)malloc(base_bytes);
    sub = (uint8_t *)calloc(1, sub_bytes);
    cbase = (uint8_t *)malloc(base_bytes + 1024);
    csub = (uint8_t *)malloc(sub_bytes + 1024);
    comp = (uint8_t *)malloc(hunk_bytes + 4096);
    if (!hunk || !base || !sub || !cbase || !csub || !comp) { rc = CHDW_ERR_MEMORY; goto done; }

    t = 0;
    for (i = 0; i < w.hunkcount; i++) {
        int f;
        long lb, ls;
        size_t clen;
        for (f = 0; f < CD_FRAMES_PER_HUNK; f++, frame_no++) {
            uint8_t *dst = base + (size_t)f * CD_MAIN;
            while (t < count && frame_no >= tr[t].start + tr[t].padded) t++;
            if (t < count && frame_no < tr[t].start + tr[t].frames) {
                if (fread(dst, 1, CD_MAIN, tr[t].f) != CD_MAIN) { rc = CHDW_ERR_IO; goto done; }
                if (tr[t].type == CHDW_TRACK_AUDIO) { /* в CHD аудио хранится big-endian */
                    int k;
                    for (k = 0; k < CD_MAIN; k += 2) { uint8_t x = dst[k]; dst[k] = dst[k + 1]; dst[k + 1] = x; }
                }
            } else {
                memset(dst, 0, CD_MAIN); /* добивка дорожки до кратности 4 кадрам и хвост */
            }
            memcpy(hunk + (size_t)f * CD_FRAME, dst, CD_MAIN);
            memset(hunk + (size_t)f * CD_FRAME + CD_MAIN, 0, CD_SUB);
        }
        emit_hunk_raw(&w, hunk, i, hunk_bytes);
        {
            long same = dedup_find(&w, i, hunk);
            if (same >= 0) { store_self(&w, i, (uint32_t)same); goto hunk_done; }
        }
        /* Секторы с верной синхронизацией и ECC хранятся без них: декодер восстановит. */
        ecc_bits = 0;
        for (f = 0; f < CD_FRAMES_PER_HUNK; f++) {
            uint8_t *sec = base + (size_t)f * CD_MAIN;
            if (memcmp(sec, sync_header, 12) == 0 && ecc_verify(sec)) {
                ecc_bits |= (uint8_t)(1u << f);
                memset(sec, 0, 12);
                ecc_clear(sec);
            }
        }
        lb = deflate_buf(&df, base, base_bytes, cbase, base_bytes + 1024);
        ls = deflate_buf(&df, sub, sub_bytes, csub, sub_bytes + 1024);
        if (lb < 0 || ls < 0 || lb > 65535) {
            rc = store_hunk(&w, i, hunk, NULL, 0);
        } else {
            /* ECC-битмап (1 байт, нули) + длина основной части (2 байта) + основная + subcode */
            clen = 1 + 2 + (size_t)lb + (size_t)ls;
            comp[0] = ecc_bits; comp[1] = (uint8_t)(lb >> 8); comp[2] = (uint8_t)lb;
            memcpy(comp + 3, cbase, (size_t)lb);
            memcpy(comp + 3 + lb, csub, (size_t)ls);
            rc = store_hunk(&w, i, hunk, comp, (long)clen);
        }
hunk_done:
        if (rc != CHDW_OK) goto done;
        if (cb && !cb(user, (uint64_t)(i + 1) * hunk_bytes > w.logicalbytes ? w.logicalbytes : (uint64_t)(i + 1) * hunk_bytes, w.logicalbytes)) {
            rc = CHDW_ERR_CANCELLED; goto done;
        }
    }
    rc = finish(&w, metas, nmeta, meta_off);
done:
    if (df_ok) deflateEnd(&df.zs);
    if (tr) for (t = 0; t < count; t++) if (tr[t].f) fclose(tr[t].f);
    if (metas) for (t = 0; t < count; t++) free(metas[t].data);
    free(tr); free(metas); free(hunk); free(base); free(sub); free(cbase); free(csub); free(comp);
    writer_close(&w);
    if (rc != CHDW_OK && opened) remove(chd_path);
    return rc;
}
