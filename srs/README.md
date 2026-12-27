# Peronella Software Requirements Specification (LaTeX)

This directory contains the formal, ISO/IEC/IEEE 29148:2018 and IEEE Std 830-1998 compliant **Software Requirements Specification (SRS)** for the **Peronella Intraday Electricity Exchange & Settlement Engine**.

## Directory Structure

- `src/main.tex` — Root LaTeX entry point, preamble, TikZ style definitions, and section includes.
- `src/main.bib` — Normative references (ISO/IEC/IEEE 29148, IEEE 830, RFC 2119, RFC 7807, W3C Trace Context, and internal Peronella ADRs).
- `src/sections/` — Modular SRS chapters:
  - `01_introduction.tex`
  - `02_overall_description.tex`
  - `03_system_features.tex`
  - `04_external_interfaces.tex`
  - `05_nonfunctional_requirements.tex`
  - `06_traceability_matrix.tex`
  - `07_appendices.tex`
- `src/diagrams/` — Self-contained native TikZ vector diagrams (`\input{diagrams/...}`).
- `src/main.pdf` — Compiled PDF artifact.

## Compiling the PDF

From `srs/src/`:

```powershell
pdflatex -interaction=nonstopmode main.tex
bibtex main
pdflatex -interaction=nonstopmode main.tex
pdflatex -interaction=nonstopmode main.tex
```

Or using `latexmk`:

```powershell
latexmk -pdf -interaction=nonstopmode main.tex
```
