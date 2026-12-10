#!/usr/bin/env python3
"""Generate the original CC0 ReaderC fixture; no downloaded books or artwork.

All fixture text and the procedurally drawn PNG are dedicated to the public
domain under CC0 1.0: https://creativecommons.org/publicdomain/zero/1.0/.
The generator uses only Python's standard library and produces identical bytes.
"""

from pathlib import Path
import struct
import zlib
from zipfile import ZIP_DEFLATED, ZIP_STORED, ZipFile, ZipInfo


def lake_png():
    width, height = 480, 180
    rows = []
    for y in range(height):
        pixels = bytearray()
        for x in range(width):
            color = (239, 199, 145) if y < 100 else (67, 118, 132)
            if (x - 340) ** 2 + (y - 58) ** 2 < 28 ** 2:
                color = (255, 242, 198)
            pixels.extend(color)
        rows.append(b"\0" + pixels)

    def chunk(kind, content):
        return struct.pack(">I", len(content)) + kind + content + struct.pack(">I", zlib.crc32(kind + content))

    return b"\x89PNG\r\n\x1a\n" + chunk(
        b"IHDR", struct.pack(">IIBBBBB", width, height, 8, 2, 0, 0, 0)
    ) + chunk(b"IDAT", zlib.compress(b"".join(rows), level=9)) + chunk(b"IEND", b"")

def generate():
    output = Path(__file__).resolve().parents[1] / "app/src/main/assets/books/reading-sample.epub"
    output.parent.mkdir(parents=True, exist_ok=True)
    chapters = [
        ("第一章：出发", "“今天去哪里？”小林问。朋友笑着说：“我们去湖边，慢慢走。”", "zh-Hans"),
        ("第二章：湖边", "湖面很安静，远处有一只小船。小林停下脚步，认真地看着落日。", "zh-Hans"),
        ("第三章：回家", "“下次再來吧！”朋友說。小林點點頭，把今天的故事記在心裡。", "zh-Hant"),
    ]
    files = {
        "mimetype": b"application/epub+zip",
        "META-INF/container.xml": b'''<?xml version="1.0"?>
<container version="1.0" xmlns="urn:oasis:names:tc:opendocument:xmlns:container">
<rootfiles><rootfile full-path="EPUB/book.opf" media-type="application/oebps-package+xml"/></rootfiles></container>''',
        "EPUB/lake.png": lake_png(),
    }
    manifest = ['<item id="nav" href="nav.xhtml" media-type="application/xhtml+xml" properties="nav"/>',
                '<item id="lake" href="lake.png" media-type="image/png"/>']
    spine, links = [], []
    for i, (title, paragraph, language) in enumerate(chapters, 1):
        paragraphs = "".join(f"<p>{paragraph}</p>" for _ in range(5))
        image = '<figure><img src="lake.png" alt="湖边的日落"/><figcaption>湖边的日落</figcaption></figure>' if i == 2 else ""
        # A harmless sentinel proves publication scripts do not run in the reader.
        script = "<script>document.addEventListener('DOMContentLoaded',()=>{document.body.innerHTML='PUBLICATION_SCRIPT_EXECUTED'})</script>"
        files[f"EPUB/chapter{i}.xhtml"] = f'''<?xml version="1.0" encoding="utf-8"?>
<html xmlns="http://www.w3.org/1999/xhtml" lang="{language}"><head><title>{title}</title>
<style>body{{line-height:1.8}} img{{max-width:100%;height:auto}} em{{font-style:normal;font-weight:bold}}</style>
{script}</head><body><h1>{title}</h1>{paragraphs}{image}
<p><em>慢慢读，一句一句来。</em> Read a little every day. 𠮷</p></body></html>'''.encode()
        manifest.append(f'<item id="c{i}" href="chapter{i}.xhtml" media-type="application/xhtml+xml"/>')
        spine.append(f'<itemref idref="c{i}"/>')
        links.append(f'<li><a href="chapter{i}.xhtml">{title}</a></li>')
    files["EPUB/nav.xhtml"] = f'''<html xmlns="http://www.w3.org/1999/xhtml" xmlns:epub="http://www.idpf.org/2007/ops"><head><title>目录</title></head>
<body><nav epub:type="toc"><ol>{''.join(links)}</ol></nav></body></html>'''.encode()
    files["EPUB/book.opf"] = f'''<?xml version="1.0" encoding="utf-8"?>
<package xmlns="http://www.idpf.org/2007/opf" version="3.0" unique-identifier="book-id">
<metadata xmlns:dc="http://purl.org/dc/elements/1.1/"><dc:identifier id="book-id">urn:readerc:original-fixture:1</dc:identifier>
<dc:title>湖边的一天</dc:title><dc:language>zh-Hans</dc:language><dc:creator>ReaderC fixture</dc:creator>
<dc:rights>CC0 1.0 Universal</dc:rights><meta property="dcterms:modified">2026-12-10T00:00:00Z</meta></metadata>
<manifest>{''.join(manifest)}</manifest><spine>{''.join(spine)}</spine></package>'''.encode()
    with ZipFile(output, "w") as archive:
        for name, content in files.items():
            info = ZipInfo(name, date_time=(2026, 12, 10, 0, 0, 0))
            info.compress_type = ZIP_STORED if name == "mimetype" else ZIP_DEFLATED
            info.external_attr = 0o644 << 16
            archive.writestr(info, content)
    print(output)


if __name__ == "__main__":
    generate()
