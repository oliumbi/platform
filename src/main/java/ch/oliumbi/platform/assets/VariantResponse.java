package ch.oliumbi.platform.assets;

public record VariantResponse(String size, String contentType, int width, int height, long bytes, String checksum) {
    public static VariantResponse fromVariant(ImageVariantEntity variant) {
        return new VariantResponse(variant.getSize().value(), variant.getFormat().contentType(),
                variant.getWidth(), variant.getHeight(), variant.getByteCount(), variant.getChecksum());
    }
}
