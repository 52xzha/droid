import hashlib, struct
def elf_hash(s):
    h=0
    for byte in s:
        h=(h<<4)+byte
        h=(h ^ ((h&0xf0000000)>>24)) & 0x0fffffff
    return h

def patch_vendor_library(blob):
    assert hashlib.sha256(blob).hexdigest()=='275bb75856f4cb248ea8678c010dccea6a6c08913cf49c9db2d1e2982c86a284'
    old=b'LIBC_PLATFORM'
    new=b'LIBC_Q'
    assert blob.count(old)==1
    pos=blob.index(old)
    rec=0xde24+0x30
    assert struct.unpack_from('<IHHII',blob,rec)==(elf_hash(old),0,4,pos-0x384c,0)
    changed=bytearray(blob)
    changed[pos:pos+len(old)]=new.ljust(len(old),b'\0')
    struct.pack_into('<I',changed,rec,elf_hash(new))
    return bytes(changed)


if __name__ == '__main__':
    import sys
    from pathlib import Path
    if len(sys.argv) != 3 or not __debug__:
        raise SystemExit('python3 camera-pdx.py INPUT.so NEW.so (assertions required)')
    patched = patch_vendor_library(Path(sys.argv[1]).read_bytes())
    with Path(sys.argv[2]).open('xb') as f:
        f.write(patched)
