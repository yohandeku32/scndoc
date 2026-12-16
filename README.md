# scndoc

A free document scanner and PDF toolbox for Android 9+. Scan a stack of pages, copy text, sign a form, or combine files into one PDF.

**No ads, subscriptions, in-app purchases, or forced watermarks.**

[Download APK](https://github.com/yohandeku32/scndoc/releases/latest/download/scndoc.apk) · [Release notes](https://github.com/yohandeku32/scndoc/releases) · [Build from source](docs/BUILD.md)

## Smart Camera

Tap **Scan** and allow camera access. Tap the center shutter to take a photo or **Gallery** on the left to import one. Check the corners, then tap **+ Page** to keep scanning or **Done** to edit. The thumbnail on the right shows the last saved page and the page count. Tap it to open the editor.

Use **Garis bantu** at the top of the camera to switch between detected corners and a full-frame manual crop. Drag a corner to see a 3× magnified view on the opposite side. The shutter mode is independent.

Tap the quality label at the top left to set a long-edge limit before cropping. Low, SD, HD and Ultra HD cap the image at 960, 1600, 3000 and 3840 px respectively. Smaller captures are never upscaled. Import resolution is independent.

[OpenCV](https://opencv.org/) analyzes grayscale previews on the device. Perspective correction uses the color image at the configured resolution, with no automatic whitening. Working pages are stored as PNG.

## Scan and edit

- **Capture** documents with automatic edge detection and perspective correction, or import PDF, JPG, and PNG files.
- **Keep the original colors** or adjust brightness, contrast, and filter strength per page. Reduce shadows and speckles, sharpen text, or preserve colored stamps. Press and hold to compare.
- **Review** fine print at up to 6× zoom. Undo or redo up to 25 edits while the document is open. Resume work from local scan history.
- **Copy text** with on-device OCR. Draw a signature or import one from a photo, then resize, rotate, and position it.
- **Export** a page as JPG or save a PDF at the original page size, A4, or F4. Choose JPG quality or set a target file size.

## Signature & Stamp Studio

Open **Paraf & Stempel** in the editor. The **Tanda tangan** tab keeps your existing signatures. In **Stempel**, take a photo or import an image you have permission to use. Crop closely around the ink on light paper, or start with a transparent PNG.

Drag to place, pinch to resize, and twist to rotate. Adjust opacity and intensity or choose Normal, Multiply, or Grayscale. Save a named copy on the device or export the isolated ink as a transparent PNG. Multiply blends with the document when applied. These are visual marks and do not certify a PDF.

## Smart Scanner

- **ID cards** — Open Alat → Pindai kartu on the home screen. Scan one or both sides, check orientation, then choose Susun A4. For imported images, open ⋮ → Susun kartu A4 in a one- or two-page document.
- **Eraser** — Tap Hapus in the editor toolbar and brush over small marks on plain paper. The tool fills the selection using nearby colors. Use Undo to revert.

## PDF Toolbox

Open **PDF Toolbox** on the home screen to merge files, reorder pages, extract a selection, or split a document into separate PDFs in a ZIP file. You can also compress a PDF, protect it with a password, or add page numbers and a custom watermark.

## Appearance and privacy

Open **⋮ → Settings** to change the app language, theme, or haptic feedback. SCNDOC no longer asks for device authentication. You can still password-protect PDF exports.

Open **⋮ → Tempat Sampah** on the home screen to restore deleted scans and PDFs from internal folders. They remain there until permanently deleted. Use Undo for individual pages while editing.

## Release history

[Full changelog](CHANGELOG.md)

| Version | Highlights |
| --- | --- |
| 1.5.4 | Fixed black launcher icon and compact camera controls. |
| 1.5.3 | Launcher icons follow the selected app theme. |
| 1.5.2 | Keep the camera orientation consistent in crop review. |
| 1.5.1 | Manual shutter, gallery on the left, scan thumbnail on the right. Removed app lock. |
| 1.5 | Choose Bahasa Indonesia or English in Settings. |
| 1.4.2 | New SCNDOC app icon and uppercase name. |
| 1.4.1 | Share a PDF or the current page as a JPG directly from the editor. |
| 1.4 | Combined signature and stamp tools, named stamp collections and transparent PNG export. |
| 1.3.2 | Import a gallery photo from the camera and review its corners before adding it. |
| 1.3 | Theme preferences, haptics, page transitions, trash and optional app lock. |
| 1.2.5 | Added a camera toolbar switch for manual cropping and a 3× corner magnifier. |
| 1.2.2 | Added four camera quality presets and separate import resolution settings. |
| 1.2.1 | OpenCV contour detection and perspective correction in Smart Camera and the crop editor. |
| 1.2 | Added a CameraX viewfinder, live edge guidance, automatic capture and a blur warning. |
| 1.1.1 | Added a Tools tab and a scrollable editor toolbar with a dedicated eraser. |
| 1.1 | Added A4 card layouts, a local eraser, and better edge detection around glare. |
| 1.0.5 | Simplified scanning and PDF Toolbox menus. |
| [1.0.4](https://github.com/yohandeku32/scndoc/releases/tag/v1.0.4-19) | Checks for leftover borders on the first scan and shows progress until the editor is ready. |
| 1.0.2–1.0.3 | Improved crop alignment, editable effects after cropping, and a default resolution of up to 3000 px. |
| 1.0–1.0.1 | Added PDF Toolbox and Signature Studio, then brought PDF tools to the home screen. |
| 0.9 | Added individual cleanup controls and before-and-after previews. |
| 0.8 | Added zoom, page thumbnails, history previews, and undo and redo. |

Since 1.0.3, scndoc saves working pages as PNG to avoid repeated JPEG compression. This can use more storage while editing.

[Report a bug](https://github.com/yohandeku32/scndoc/issues/new) with your app version, Android version, and steps to reproduce it. Remove personal details from any sample documents.
