package id.scndoc.app;

/** The viewfinder at shutter time, independent of later display rotations. */
final class CapturePose {
    private final boolean landscape;
    private final int sensorDegrees;

    CapturePose(int width, int height, int sensorDegrees) {
        landscape = width > height;
        this.sensorDegrees = sensorDegrees;
    }

    // ImageDecoder already applies EXIF. Only correct a remaining axis mismatch.
    int correction(int width, int height, int exifDegrees) {
        if (width == height || (width > height) == landscape) return 0;
        int delta = (sensorDegrees - exifDegrees + 360) % 360;
        if (delta == 90 || delta == 270) return delta;
        // Some cameras rotate the pixels themselves but keep an extra EXIF turn.
        if (exifDegrees == 90 || exifDegrees == 270) return 360 - exifDegrees;
        return sensorDegrees == 270 || sensorDegrees == 180 ? 270 : 90;
    }
}
