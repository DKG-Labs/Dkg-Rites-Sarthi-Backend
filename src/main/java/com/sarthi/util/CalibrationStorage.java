package com.sarthi.util;

/**
 * Azure Blob layout for calibration documents of all products: one private container, one folder per product
 * ("erc/", "sleeper/", "railpad/"). The container is created on first upload.
 */
public final class CalibrationStorage {

    public static final String CONTAINER = "sarthi-calibration-docs";

    public enum Product {
        ERC("erc"), SLEEPER("sleeper"), RAILPAD("railpad");

        private final String folder;

        Product(String folder) {
            this.folder = folder;
        }

        public String folder() {
            return folder;
        }

        /** "railpad/plant/{plant}/" — Rail Pad and Sleeper registers are kept per plant. */
        public String plantFolder(String plantId) {
            return folder + "/plant/" + safe(plantId) + "/";
        }

        /** "erc/vendor/{vendorCode}/" — ERC registers are kept per vendor. */
        public String vendorFolder(String vendorCode) {
            return folder + "/vendor/" + safe(vendorCode) + "/";
        }

        private static String safe(String id) {
            return (id == null ? "" : id.trim()).replaceAll("[^A-Za-z0-9_-]", "_");
        }
    }

    private CalibrationStorage() {}
}
