#!/bin/sh
# Render the deck to PDF + PNG previews and a contact sheet (preview only).
set -e
cd "$(dirname "$0")"
rm -rf preview && mkdir preview
soffice --headless --convert-to pdf --outdir preview Marina_Tsvetaeva.pptx >/dev/null 2>&1
pdftoppm -r 110 -png preview/Marina_Tsvetaeva.pdf preview/s
pdffonts preview/Marina_Tsvetaeva.pdf | awk 'NR>2{print $1}' | sort -u | tr '\n' ' '
echo
ls preview | wc -l
