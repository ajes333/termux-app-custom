#define _GNU_SOURCE
#include <dirent.h>
#include <errno.h>
#include <fcntl.h>
#include <signal.h>
#include <stdint.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <sys/stat.h>
#include <sys/types.h>
#include <sys/wait.h>
#include <unistd.h>

static const char OLD_PAT[] = "data/data/com.termux";
static const char NEW_PAT[] = "data/data/com.rezmux";
#define PAT_LEN 20

static const char REAL_DPKG[] = "/data/data/com.rezmux/files/usr/bin/dpkg";
static const char REZMUX_BIN_DIR[] = "/data/data/com.rezmux/files/usr/bin";
static const char REZMUX_TMP_DIR[] = "/data/data/com.rezmux/files/usr/tmp";

static volatile sig_atomic_t g_child_pid = 0;

static void forward_signal(int sig) {
    if (g_child_pid > 0) {
        kill((pid_t)g_child_pid, sig);
    }
}

static ssize_t read_full(int fd, void *buf, size_t count) {
    uint8_t *p = (uint8_t *)buf;
    size_t total = 0;
    while (total < count) {
        ssize_t n = read(fd, p + total, count - total);
        if (n < 0) {
            if (errno == EINTR) continue;
            return -1;
        }
        if (n == 0) break;
        total += (size_t)n;
    }
    return (ssize_t)total;
}

static int write_full(int fd, const void *buf, size_t count) {
    const uint8_t *p = (const uint8_t *)buf;
    size_t total = 0;
    while (total < count) {
        ssize_t n = write(fd, p + total, count - total);
        if (n < 0) {
            if (errno == EINTR) continue;
            return -1;
        }
        total += (size_t)n;
    }
    return 0;
}

static void patch_bytes_inplace(uint8_t *buf, size_t len) {
    if (len < PAT_LEN) return;
    size_t limit = len - PAT_LEN;
    for (size_t i = 0; i <= limit; i++) {
        if (buf[i] == (uint8_t)OLD_PAT[0] && buf[i + 14] == (uint8_t)OLD_PAT[14]) {
            if (memcmp(buf + i, OLD_PAT, PAT_LEN) == 0) {
                memcpy(buf + i, NEW_PAT, PAT_LEN);
                i += PAT_LEN - 1;
            }
        }
    }
}

static int is_zero_block(const uint8_t *blk) {
    for (size_t i = 0; i < 512; i++) {
        if (blk[i] != 0) return 0;
    }
    return 1;
}

static uint64_t parse_tar_size(const uint8_t *field) {
    if (field[0] & 0x80) {
        uint64_t val = field[0] & 0x7f;
        for (int i = 1; i < 12; i++) {
            val = (val << 8) | field[i];
        }
        return val;
    }
    uint64_t val = 0;
    int i = 0;
    while (i < 12 && (field[i] == ' ' || field[i] == '\0')) i++;
    while (i < 12 && field[i] >= '0' && field[i] <= '7') {
        val = (val << 3) | (uint64_t)(field[i] - '0');
        i++;
    }
    return val;
}

static void recompute_tar_checksum(uint8_t *hdr) {
    memset(hdr + 148, ' ', 8);
    unsigned int sum = 0;
    for (int i = 0; i < 512; i++) {
        sum += hdr[i];
    }
    char chk[8];
    snprintf(chk, sizeof(chk), "%06o", sum);
    memcpy(hdr + 148, chk, 6);
    hdr[154] = '\0';
    hdr[155] = ' ';
}

static int patch_tar_stream(int in_fd, int out_fd) {
    uint8_t hdr[512];
    const size_t CHUNK = 65536;
    const size_t OVERLAP = PAT_LEN - 1;
    uint8_t *buf = (uint8_t *)malloc(OVERLAP + CHUNK);
    if (!buf) return -1;

    while (1) {
        ssize_t n = read_full(in_fd, hdr, 512);
        if (n < 0) {
            free(buf);
            return -1;
        }
        if (n == 0) break;
        if (n < 512) {
            if (write_full(out_fd, hdr, (size_t)n) < 0) {
                free(buf);
                return -1;
            }
            break;
        }
        if (is_zero_block(hdr)) {
            if (write_full(out_fd, hdr, 512) < 0) {
                free(buf);
                return -1;
            }
            continue;
        }

        uint64_t file_size = parse_tar_size(hdr + 124);
        patch_bytes_inplace(hdr, 512);
        recompute_tar_checksum(hdr);

        if (write_full(out_fd, hdr, 512) < 0) {
            free(buf);
            return -1;
        }

        uint64_t rem = (file_size + 511ULL) & ~511ULL;
        size_t carry = 0;
        while (rem > 0) {
            size_t want = rem > CHUNK ? CHUNK : (size_t)rem;
            ssize_t r = read_full(in_fd, buf + carry, want);
            if (r <= 0) {
                free(buf);
                return -1;
            }
            size_t total = carry + (size_t)r;
            patch_bytes_inplace(buf, total);
            rem -= (uint64_t)r;

            if (rem > 0 && total > OVERLAP) {
                size_t flush_len = total - OVERLAP;
                if (write_full(out_fd, buf, flush_len) < 0) {
                    free(buf);
                    return -1;
                }
                memmove(buf, buf + flush_len, OVERLAP);
                carry = OVERLAP;
            } else if (rem == 0) {
                if (write_full(out_fd, buf, total) < 0) {
                    free(buf);
                    return -1;
                }
                carry = 0;
            } else {
                carry = total;
            }
        }
    }

    free(buf);
    return 0;
}

static int copy_bytes_fd(int in_fd, int out_fd, uint64_t size) {
    uint8_t buf[65536];
    uint64_t rem = size;
    while (rem > 0) {
        size_t want = rem > sizeof(buf) ? sizeof(buf) : (size_t)rem;
        ssize_t r = read_full(in_fd, buf, want);
        if (r <= 0) return -1;
        if (write_full(out_fd, buf, (size_t)r) < 0) return -1;
        rem -= (uint64_t)r;
    }
    return 0;
}

static int write_ar_member(int out_fd, const char *name, const char *orig_hdr, int src_fd, uint64_t size) {
    char hdr[61];
    char mtime[13], uid[7], gid[7], mode[9];
    memcpy(mtime, orig_hdr + 16, 12); mtime[12] = '\0';
    memcpy(uid, orig_hdr + 28, 6); uid[6] = '\0';
    memcpy(gid, orig_hdr + 34, 6); gid[6] = '\0';
    memcpy(mode, orig_hdr + 40, 8); mode[8] = '\0';

    snprintf(hdr, sizeof(hdr), "%-16.16s%-12.12s%-6.6s%-6.6s%-8.8s%-10llu`\n",
             name, mtime, uid, gid, mode, (unsigned long long)size);
    if (write_full(out_fd, hdr, 60) < 0) return -1;

    if (lseek(src_fd, 0, SEEK_SET) < 0) return -1;
    if (copy_bytes_fd(src_fd, out_fd, size) < 0) return -1;
    if (size & 1ULL) {
        char pad = '\n';
        if (write_full(out_fd, &pad, 1) < 0) return -1;
    }
    return 0;
}

static const char *find_decompressor(const char *ext) {
    if (strcmp(ext, ".gz") == 0) return "gzip";
    if (strcmp(ext, ".xz") == 0) return "xz";
    if (strcmp(ext, ".lzma") == 0) return "xz";
    if (strcmp(ext, ".zst") == 0) return "zstd";
    if (strcmp(ext, ".bz2") == 0) return "bzip2";
    return NULL;
}

static int process_tar_member(const char *in_path, off_t member_off, uint64_t member_size,
                              const char *decomp_tool, int tmp_out_fd) {
    if (!decomp_tool) {
        int pfd[2];
        if (pipe(pfd) < 0) return -1;
        pid_t feeder = fork();
        if (feeder < 0) {
            close(pfd[0]); close(pfd[1]);
            return -1;
        }
        if (feeder == 0) {
            close(pfd[0]);
            int rfd = open(in_path, O_RDONLY);
            if (rfd < 0 || lseek(rfd, member_off, SEEK_SET) < 0) _exit(2);
            int rc = copy_bytes_fd(rfd, pfd[1], member_size);
            close(rfd);
            close(pfd[1]);
            _exit(rc == 0 ? 0 : 1);
        }
        close(pfd[1]);
        int rc = patch_tar_stream(pfd[0], tmp_out_fd);
        close(pfd[0]);
        int st = 0;
        while (waitpid(feeder, &st, 0) < 0 && errno == EINTR) {}
        if (rc != 0 || !WIFEXITED(st) || WEXITSTATUS(st) != 0) return -1;
        return 0;
    }

    int in_pipe[2], out_pipe[2];
    if (pipe(in_pipe) < 0) return -1;
    if (pipe(out_pipe) < 0) {
        close(in_pipe[0]); close(in_pipe[1]);
        return -1;
    }

    pid_t feeder = fork();
    if (feeder < 0) {
        close(in_pipe[0]); close(in_pipe[1]);
        close(out_pipe[0]); close(out_pipe[1]);
        return -1;
    }
    if (feeder == 0) {
        close(in_pipe[0]);
        close(out_pipe[0]);
        close(out_pipe[1]);
        int rfd = open(in_path, O_RDONLY);
        if (rfd < 0 || lseek(rfd, member_off, SEEK_SET) < 0) _exit(2);
        int rc = copy_bytes_fd(rfd, in_pipe[1], member_size);
        close(rfd);
        close(in_pipe[1]);
        _exit(rc == 0 ? 0 : 3);
    }

    pid_t decomp = fork();
    if (decomp < 0) {
        close(in_pipe[0]); close(in_pipe[1]);
        close(out_pipe[0]); close(out_pipe[1]);
        waitpid(feeder, NULL, 0);
        return -1;
    }
    if (decomp == 0) {
        dup2(in_pipe[0], STDIN_FILENO);
        dup2(out_pipe[1], STDOUT_FILENO);
        close(in_pipe[0]); close(in_pipe[1]);
        close(out_pipe[0]); close(out_pipe[1]);
        char full_path[256];
        snprintf(full_path, sizeof(full_path), "%s/%s", REZMUX_BIN_DIR, decomp_tool);
        execl(full_path, decomp_tool, "-dc", (char *)NULL);
        execlp(decomp_tool, decomp_tool, "-dc", (char *)NULL);
        _exit(127);
    }

    close(in_pipe[0]);
    close(in_pipe[1]);
    close(out_pipe[1]);

    int rc = patch_tar_stream(out_pipe[0], tmp_out_fd);
    close(out_pipe[0]);

    int st1 = 0, st2 = 0;
    while (waitpid(feeder, &st1, 0) < 0 && errno == EINTR) {}
    while (waitpid(decomp, &st2, 0) < 0 && errno == EINTR) {}

    if (rc != 0) return -1;
    if (!WIFEXITED(st1) || WEXITSTATUS(st1) != 0) return -1;
    if (!WIFEXITED(st2) || WEXITSTATUS(st2) != 0) return -1;
    return 0;
}

static int patch_deb_file(const char *in_path, const char *out_path, const char *tmpdir) {
    int in_fd = open(in_path, O_RDONLY);
    if (in_fd < 0) return -1;

    char magic[8];
    if (read_full(in_fd, magic, 8) != 8 || memcmp(magic, "!<arch>\n", 8) != 0) {
        close(in_fd);
        return -1;
    }

    int out_fd = open(out_path, O_WRONLY | O_CREAT | O_TRUNC, 0644);
    if (out_fd < 0) {
        close(in_fd);
        return -1;
    }

    if (write_full(out_fd, "!<arch>\n", 8) < 0) {
        close(in_fd); close(out_fd);
        return -1;
    }

    char tmp_tpl[512];
    while (1) {
        char ar_hdr[60];
        ssize_t n = read_full(in_fd, ar_hdr, 60);
        if (n == 0) break;
        if (n != 60 || ar_hdr[58] != '`' || ar_hdr[59] != '\n') {
            close(in_fd); close(out_fd);
            return -1;
        }

        char name[17];
        memcpy(name, ar_hdr, 16);
        name[16] = '\0';
        for (int i = 15; i >= 0 && (name[i] == ' ' || name[i] == '/'); i--) name[i] = '\0';

        char size_str[11];
        memcpy(size_str, ar_hdr + 48, 10);
        size_str[10] = '\0';
        uint64_t member_size = strtoull(size_str, NULL, 10);

        off_t member_off = lseek(in_fd, 0, SEEK_CUR);
        if (member_off < 0) {
            close(in_fd); close(out_fd);
            return -1;
        }

        const char *base_tar = NULL;
        const char *ext = NULL;
        if (strncmp(name, "control.tar", 11) == 0) {
            base_tar = "control.tar";
            ext = name + 11;
        } else if (strncmp(name, "data.tar", 8) == 0) {
            base_tar = "data.tar";
            ext = name + 8;
        }

        if (base_tar && (ext[0] == '\0' || find_decompressor(ext) != NULL)) {
            const char *tool = (ext[0] == '\0') ? NULL : find_decompressor(ext);
            snprintf(tmp_tpl, sizeof(tmp_tpl), "%s/rezmux-tar-XXXXXX", tmpdir);
            int tmp_fd = mkstemp(tmp_tpl);
            if (tmp_fd < 0) {
                close(in_fd); close(out_fd);
                return -1;
            }
            unlink(tmp_tpl);

            if (process_tar_member(in_path, member_off, member_size, tool, tmp_fd) != 0) {
                close(tmp_fd); close(in_fd); close(out_fd);
                return -1;
            }

            struct stat st;
            if (fstat(tmp_fd, &st) < 0) {
                close(tmp_fd); close(in_fd); close(out_fd);
                return -1;
            }

            if (write_ar_member(out_fd, base_tar, ar_hdr, tmp_fd, (uint64_t)st.st_size) != 0) {
                close(tmp_fd); close(in_fd); close(out_fd);
                return -1;
            }
            close(tmp_fd);

            off_t next_off = member_off + (off_t)member_size + (off_t)(member_size & 1ULL);
            if (lseek(in_fd, next_off, SEEK_SET) < 0) {
                close(in_fd); close(out_fd);
                return -1;
            }
        } else {
            if (write_full(out_fd, ar_hdr, 60) < 0) {
                close(in_fd); close(out_fd);
                return -1;
            }
            if (copy_bytes_fd(in_fd, out_fd, member_size) != 0) {
                close(in_fd); close(out_fd);
                return -1;
            }
            if (member_size & 1ULL) {
                char pad = '\n';
                if (write_full(out_fd, &pad, 1) < 0) {
                    close(in_fd); close(out_fd);
                    return -1;
                }
                if (lseek(in_fd, 1, SEEK_CUR) < 0) {
                    close(in_fd); close(out_fd);
                    return -1;
                }
            }
        }
    }

    close(in_fd);
    close(out_fd);
    return 0;
}

static int is_existing_deb_file(const char *path) {
    if (!path) return 0;
    size_t len = strlen(path);
    if (len < 5 || strcmp(path + len - 4, ".deb") != 0) return 0;
    struct stat st;
    if (stat(path, &st) != 0) return 0;
    return S_ISREG(st.st_mode);
}

static void cleanup_tmpdir(const char *dir) {
    if (!dir || !dir[0]) return;
    DIR *d = opendir(dir);
    if (d) {
        struct dirent *ent;
        char path[1024];
        while ((ent = readdir(d)) != NULL) {
            if (strcmp(ent->d_name, ".") == 0 || strcmp(ent->d_name, "..") == 0) continue;
            snprintf(path, sizeof(path), "%s/%s", dir, ent->d_name);
            unlink(path);
        }
        closedir(d);
    }
    rmdir(dir);
}

static const char *get_real_dpkg_path(void) {
    const char *env = getenv("REZMUX_REAL_DPKG");
    if (env && env[0]) return env;
    if (access(REAL_DPKG, X_OK) == 0) return REAL_DPKG;
    return "dpkg";
}

static int run_dpkg_wrapper(int argc, char **argv) {
    const char *dpkg_bin = get_real_dpkg_path();

    int has_deb = 0;
    for (int i = 1; i < argc; i++) {
        if (is_existing_deb_file(argv[i])) {
            has_deb = 1;
            break;
        }
    }

    if (!has_deb) {
        argv[0] = (char *)dpkg_bin;
        execvp(dpkg_bin, argv);
        perror("rezmux-dpkg: exec dpkg");
        return 127;
    }

    const char *base_tmp = getenv("TMPDIR");
    if (!base_tmp || !base_tmp[0]) base_tmp = REZMUX_TMP_DIR;
    mkdir(base_tmp, 0700);

    char work_dir[512];
    snprintf(work_dir, sizeof(work_dir), "%s/rezmux-dpkg-XXXXXX", base_tmp);
    if (!mkdtemp(work_dir)) {
        snprintf(work_dir, sizeof(work_dir), "/tmp/rezmux-dpkg-XXXXXX");
        if (!mkdtemp(work_dir)) {
            perror("rezmux-dpkg: mkdtemp");
            return 1;
        }
    }

    char **new_argv = (char **)calloc((size_t)argc + 1, sizeof(char *));
    char **alloc_paths = (char **)calloc((size_t)argc, sizeof(char *));
    if (!new_argv || !alloc_paths) {
        cleanup_tmpdir(work_dir);
        free(new_argv);
        free(alloc_paths);
        return 1;
    }

    new_argv[0] = (char *)dpkg_bin;
    int patch_idx = 0;
    for (int i = 1; i < argc; i++) {
        if (is_existing_deb_file(argv[i])) {
            const char *base = strrchr(argv[i], '/');
            base = base ? (base + 1) : argv[i];
            size_t out_len = strlen(work_dir) + strlen(base) + 32;
            char *out_path = (char *)malloc(out_len);
            if (!out_path) {
                cleanup_tmpdir(work_dir);
                return 1;
            }
            snprintf(out_path, out_len, "%s/%04d_%s", work_dir, patch_idx++, base);
            if (patch_deb_file(argv[i], out_path, work_dir) == 0) {
                alloc_paths[i] = out_path;
                new_argv[i] = out_path;
            } else {
                fprintf(stderr, "rezmux-dpkg: warning: failed to rewrite %s, passing original\n", argv[i]);
                free(out_path);
                new_argv[i] = argv[i];
            }
        } else {
            new_argv[i] = argv[i];
        }
    }
    new_argv[argc] = NULL;

    signal(SIGINT, forward_signal);
    signal(SIGTERM, forward_signal);

    pid_t pid = fork();
    if (pid < 0) {
        perror("rezmux-dpkg: fork");
        cleanup_tmpdir(work_dir);
        for (int i = 0; i < argc; i++) free(alloc_paths[i]);
        free(alloc_paths);
        free(new_argv);
        return 1;
    }
    if (pid == 0) {
        signal(SIGINT, SIG_DFL);
        signal(SIGTERM, SIG_DFL);
        execvp(dpkg_bin, new_argv);
        perror("rezmux-dpkg: exec dpkg");
        _exit(127);
    }

    g_child_pid = pid;
    int status = 0;
    while (waitpid(pid, &status, 0) < 0 && errno == EINTR) {}
    g_child_pid = 0;

    cleanup_tmpdir(work_dir);
    for (int i = 0; i < argc; i++) free(alloc_paths[i]);
    free(alloc_paths);
    free(new_argv);

    if (WIFEXITED(status)) return WEXITSTATUS(status);
    if (WIFSIGNALED(status)) return 128 + WTERMSIG(status);
    return 1;
}

int main(int argc, char **argv) {
    if (argc >= 2 && strcmp(argv[1], "--patch") == 0) {
        if (argc != 4) {
            fprintf(stderr, "Usage: %s --patch <input.deb> <output.deb>\n", argv[0]);
            return 2;
        }
        const char *tmpdir = getenv("TMPDIR");
        if (!tmpdir || !tmpdir[0]) tmpdir = REZMUX_TMP_DIR;
        return patch_deb_file(argv[2], argv[3], tmpdir) == 0 ? 0 : 1;
    }

    if (argc >= 2 && strcmp(argv[1], "--dpkg-wrap") == 0) {
        return run_dpkg_wrapper(argc - 1, argv + 1);
    }

    const char *prog = strrchr(argv[0], '/');
    prog = prog ? (prog + 1) : argv[0];
    if (strstr(prog, "dpkg") != NULL) {
        return run_dpkg_wrapper(argc, argv);
    }

    return run_dpkg_wrapper(argc, argv);
}
