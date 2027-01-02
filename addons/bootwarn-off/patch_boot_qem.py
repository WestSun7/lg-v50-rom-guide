import sys, struct, gzip, zlib, hashlib

def align(n, p):
    return ((n + p - 1) // p) * p

def patch_boot_img(in_path, out_path):
    boot = open(in_path, 'rb').read()
    fmt = '<8s10I16s512s32s1024sIQIIQ'
    hdr = list(struct.unpack_from(fmt, boot, 0))
    magic, ksz, kaddr, rsz, raddr, ssz, saddr, taddr, pgsz, hdr_ver, os_ver, name, cmdline, id_b, extra, rec_sz, rec_off, hdr_sz, dtb_sz, dtb_addr = hdr
    assert magic == b'ANDROID!', f'Bad magic: {magic}'
    assert hdr_ver == 2, f'Expected boot header v2, got {hdr_ver}'

    ok = pgsz
    or_ = ok + align(ksz, pgsz)
    os_ = or_ + align(rsz, pgsz)
    ord_ = os_ + align(ssz, pgsz)
    od = ord_ + align(rec_sz, pgsz)

    kernel_gz = boot[ok:ok+ksz]
    ramdisk = boot[or_:or_+rsz]
    second = boot[os_:os_+ssz]
    rec_dtbo = boot[ord_:ord_+rec_sz]
    dtb = boot[od:od+dtb_sz]

    dec = zlib.decompressobj(16 + zlib.MAX_WBITS)
    img = bytearray(dec.decompress(kernel_gz))
    assert len(dec.unused_data) == 0, f'Unexpected trailing data after kernel gzip: {len(dec.unused_data)}'

    needle = b'androidboot.mode=\x00'
    pos = img.find(needle)
    assert pos >= 0, 'androidboot.mode= __setup string not found in kernel Image'
    assert img.find(needle, pos + 1) == -1, 'Multiple androidboot.mode= strings found; aborting'

    # Patch single byte: "androidboot.mode=\0" -> "androidboot.modx=\0"
    # Prevents lge_boot_mode_init() and unified_bootmode_android() from switching
    # lge_boot_mode / veneer charging mode to qem_56k / M_A (keeps LGE_BOOT_MODE_NORMAL & A_N).
    patch_off = pos + len(b'androidboot.mod')
    assert img[patch_off] == ord('e')
    img[patch_off] = ord('x')

    new_k = gzip.compress(bytes(img), compresslevel=9, mtime=0)
    verify_img = gzip.decompress(new_k)
    assert len(verify_img) == len(img)
    diffs = [i for i in range(len(img)) if verify_img[i] != (img[i] if i != patch_off else ord('e'))]
    assert diffs == [patch_off], f'Diff check failed: {diffs}'

    new_ksz = len(new_k)
    h = hashlib.sha1()
    for data, sz in [(new_k, new_ksz), (ramdisk, rsz), (second, ssz), (rec_dtbo, rec_sz), (dtb, dtb_sz)]:
        h.update(data)
        h.update(struct.pack('<I', sz))
    new_id = h.digest() + b'\x00' * 12

    hdr[1] = new_ksz
    hdr[13] = new_id
    new_hdr = struct.pack(fmt, *hdr).ljust(pgsz, b'\x00')

    out = bytearray()
    out += new_hdr
    out += new_k.ljust(align(new_ksz, pgsz), b'\x00')
    out += ramdisk.ljust(align(rsz, pgsz), b'\x00')
    if ssz:
        out += second.ljust(align(ssz, pgsz), b'\x00')
    if rec_sz:
        out += rec_dtbo.ljust(align(rec_sz, pgsz), b'\x00')
    out += dtb.ljust(align(dtb_sz, pgsz), b'\x00')

    open(out_path, 'wb').write(out)
    print(f'Patched kernel offset {hex(patch_off)} (androidboot.mode= -> androidboot.modx=)')
    print(f'Old ksz={ksz}, New ksz={new_ksz}, Out image={len(out)} bytes')
    print(f'New boot sha1 id={new_id[:20].hex()}')
    print(f'Output sha256={hashlib.sha256(out).hexdigest()}')

if __name__ == '__main__':
    patch_boot_img(sys.argv[1], sys.argv[2])
