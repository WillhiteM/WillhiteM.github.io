package com.example.mattwillhite_inventoryapp;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteException;
import android.database.sqlite.SQLiteOpenHelper;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;


public class DatabaseHelper extends SQLiteOpenHelper {

    public static class ReorderRecommendation {
        public final int inventoryId;
        public final String productName;
        public final int currentQuantity;
        public final double averageDailyUsage;
        public final double reorderPoint;
        public final double daysRemaining;
        public final int recommendedQuantity;

        public ReorderRecommendation(
                int inventoryId,
                String productName,
                int currentQuantity,
                double averageDailyUsage,
                double reorderPoint,
                double daysRemaining,
                int recommendedQuantity) {

            this.inventoryId = inventoryId;
            this.productName = productName;
            this.currentQuantity = currentQuantity;
            this.averageDailyUsage = averageDailyUsage;
            this.reorderPoint = reorderPoint;
            this.daysRemaining = daysRemaining;
            this.recommendedQuantity = recommendedQuantity;
        }
    }

    public static class BatchStockChange {
        public final int inventoryId;
        public final int quantityChange;

        public BatchStockChange(int inventoryId, int quantityChange) {
            this.inventoryId = inventoryId;
            this.quantityChange = quantityChange;
        }
    }

    private static final String DATABASE_NAME = "inventory_app.db";
    private static final int DATABASE_VERSION = 4;
    private static final int USAGE_ANALYSIS_DAYS = 30;
    private static final long MILLIS_PER_DAY = 24L * 60 * 60 * 1000;

    // User table and columns
    private static final String TABLE_USERS = "users";
    private static final String COLUMN_USER_ID = "id";
    private static final String COLUMN_USERNAME = "username";
    private static final String COLUMN_PASSWORD = "password";

    // Inventory table and columns
    private static final String TABLE_INVENTORY = "inventory";
    private static final String COLUMN_ITEM_ID = "id";
    private static final String COLUMN_ITEM_NAME = "item_name";
    private static final String COLUMN_QUANTITY = "quantity";
    // Product table and columns
    private static final String TABLE_PRODUCTS = "products";
    private static final String COLUMN_PRODUCT_ID = "id";
    private static final String COLUMN_PRODUCT_NAME = "product_name";
    private static final String COLUMN_BARCODE = "barcode";
    private static final String COLUMN_BRAND = "brand";
    private static final String COLUMN_SUPPLIER_REF_ID = "supplier_id";

    // Supplier table and columns
    private static final String TABLE_SUPPLIERS = "suppliers";
    private static final String COLUMN_SUPPLIER_ID = "id";
    private static final String COLUMN_SUPPLIER_NAME = "supplier_name";
    private static final String COLUMN_SUPPLIER_PHONE = "phone";
    private static final String COLUMN_SUPPLIER_EMAIL = "email";
    private static final String COLUMN_SUPPLIER_WEBSITE = "website";
    // Additional inventory columns
    private static final String COLUMN_PRODUCT_REF_ID = "product_id";
    private static final String COLUMN_CATEGORY = "category";
    private static final String COLUMN_REORDER_THRESHOLD = "reorder_threshold";
    // Stock transaction history table and columns
    private static final String TABLE_STOCK_TRANSACTIONS = "stock_transactions";
    private static final String COLUMN_TRANSACTION_ID = "id";
    private static final String COLUMN_TRANSACTION_INVENTORY_ID = "inventory_id";
    private static final String COLUMN_TRANSACTION_USER_ID = "user_id";
    private static final String COLUMN_TRANSACTION_TYPE = "transaction_type";
    private static final String COLUMN_TRANSACTION_QUANTITY = "quantity";
    private static final String COLUMN_TRANSACTION_DATE = "transaction_date";

    // Creates the supplier table structure.
    private String getSupplierTableSql() {
        return "CREATE TABLE IF NOT EXISTS " + TABLE_SUPPLIERS + " (" +
                COLUMN_SUPPLIER_ID + " INTEGER PRIMARY KEY AUTOINCREMENT, " +
                COLUMN_SUPPLIER_NAME + " TEXT NOT NULL COLLATE NOCASE UNIQUE, " +
                COLUMN_SUPPLIER_PHONE + " TEXT, " +
                COLUMN_SUPPLIER_EMAIL + " TEXT, " +
                COLUMN_SUPPLIER_WEBSITE + " TEXT)";
    }

    // Creates indexes to improve database integrity and query performance.
    private void createDatabaseIndexes(SQLiteDatabase db) {

        // Prevent duplicate product barcodes while allowing missing barcodes.
        db.execSQL(
                "CREATE UNIQUE INDEX IF NOT EXISTS idx_products_barcode " +
                        "ON " + TABLE_PRODUCTS + "(" + COLUMN_BARCODE + ") " +
                        "WHERE " + COLUMN_BARCODE + " IS NOT NULL AND " +
                        COLUMN_BARCODE + " != ''"
        );

        // Improve product searches by name.
        db.execSQL(
                "CREATE INDEX IF NOT EXISTS idx_products_name " +
                        "ON " + TABLE_PRODUCTS + "(" +
                        COLUMN_PRODUCT_NAME + " COLLATE NOCASE)"
        );

        // Improve supplier-based product searches.
        db.execSQL(
                "CREATE INDEX IF NOT EXISTS idx_products_supplier " +
                        "ON " + TABLE_PRODUCTS + "(" +
                        COLUMN_SUPPLIER_REF_ID + ")"
        );

        // Improve inventory transaction history searches.
        db.execSQL(
                "CREATE INDEX IF NOT EXISTS idx_transactions_inventory " +
                        "ON " + TABLE_STOCK_TRANSACTIONS + "(" +
                        COLUMN_TRANSACTION_INVENTORY_ID + ", " +
                        COLUMN_TRANSACTION_DATE + ")"
        );

        // Improve historical usage calculations for reorder recommendations.
        db.execSQL(
                "CREATE INDEX IF NOT EXISTS idx_transactions_usage " +
                        "ON " + TABLE_STOCK_TRANSACTIONS + "(" +
                        COLUMN_TRANSACTION_TYPE + ", " +
                        COLUMN_TRANSACTION_DATE + ", " +
                        COLUMN_TRANSACTION_INVENTORY_ID + ")"
        );
    }
    private String getInventoryTableSql(String tableName) {
        return "CREATE TABLE " + tableName + " (" +
                COLUMN_ITEM_ID + " INTEGER PRIMARY KEY AUTOINCREMENT, " +
                COLUMN_PRODUCT_REF_ID + " INTEGER NOT NULL, " +
                COLUMN_CATEGORY + " TEXT NOT NULL, " +
                COLUMN_QUANTITY + " INTEGER NOT NULL DEFAULT 0 " +
                "CHECK (" + COLUMN_QUANTITY + " >= 0), " +
                COLUMN_REORDER_THRESHOLD + " INTEGER " +
                "CHECK (" + COLUMN_REORDER_THRESHOLD + " IS NULL OR " +
                COLUMN_REORDER_THRESHOLD + " >= 0), " +
                "FOREIGN KEY (" + COLUMN_PRODUCT_REF_ID + ") " +
                "REFERENCES " + TABLE_PRODUCTS + "(" + COLUMN_PRODUCT_ID + "), " +
                "UNIQUE (" + COLUMN_PRODUCT_REF_ID + ", " + COLUMN_CATEGORY + "))";
    }

    public DatabaseHelper(Context context) {
        super(context, DATABASE_NAME, null, DATABASE_VERSION);
    }

    @Override
    public void onConfigure(SQLiteDatabase db) {
        super.onConfigure(db);
        db.setForeignKeyConstraintsEnabled(true);
    }

    private void migrateToVersion2(SQLiteDatabase db) {
        // Create the products table for existing databases.
        db.execSQL(
                "CREATE TABLE IF NOT EXISTS " + TABLE_PRODUCTS + " (" +
                        COLUMN_PRODUCT_ID + " INTEGER PRIMARY KEY AUTOINCREMENT, " +
                        COLUMN_PRODUCT_NAME + " TEXT NOT NULL, " +
                        COLUMN_BARCODE + " TEXT)"
        );

        // Preserve each existing inventory item as a product.
        db.execSQL(
                "INSERT INTO " + TABLE_PRODUCTS + " (" +
                        COLUMN_PRODUCT_ID + ", " +
                        COLUMN_PRODUCT_NAME + ") " +
                        "SELECT " + COLUMN_ITEM_ID + ", " +
                        COLUMN_ITEM_NAME +
                        " FROM " + TABLE_INVENTORY
        );

        // Create a temporary inventory table using the updated structure.
        db.execSQL(getInventoryTableSql("inventory_new"));

        // Copy existing inventory records into the new structure.
        db.execSQL(
                "INSERT INTO inventory_new (" +
                        COLUMN_ITEM_ID + ", " +
                        COLUMN_PRODUCT_REF_ID + ", " +
                        COLUMN_CATEGORY + ", " +
                        COLUMN_QUANTITY + ") " +
                        "SELECT " +
                        COLUMN_ITEM_ID + ", " +
                        COLUMN_ITEM_ID + ", " +
                        "'Uncategorized', " +
                        COLUMN_QUANTITY +
                        " FROM " + TABLE_INVENTORY
        );

        // Verify that every original inventory record was copied.
        try (Cursor cursor = db.rawQuery(
                "SELECT " +
                        "(SELECT COUNT(*) FROM " + TABLE_INVENTORY + "), " +
                        "(SELECT COUNT(*) FROM inventory_new)",
                null
        )) {
            if (!cursor.moveToFirst() ||
                    cursor.getLong(0) != cursor.getLong(1)) {
                throw new SQLiteException(
                        "Inventory migration failed: record counts do not match"
                );
            }
        }

        // Verify that each inventory item's quantity was preserved.
        try (Cursor cursor = db.rawQuery(
                "SELECT old." + COLUMN_ITEM_ID +
                        " FROM " + TABLE_INVENTORY + " old " +
                        "LEFT JOIN inventory_new updated " +
                        "ON old." + COLUMN_ITEM_ID +
                        " = updated." + COLUMN_ITEM_ID + " " +
                        "WHERE updated." + COLUMN_ITEM_ID + " IS NULL " +
                        "OR old." + COLUMN_QUANTITY +
                        " != updated." + COLUMN_QUANTITY,
                null
        )) {
            if (cursor.moveToFirst()) {
                throw new SQLiteException(
                        "Inventory migration failed: quantities do not match"
                );
            }
        }

        // Verify that original product names were preserved.
        try (Cursor cursor = db.rawQuery(
                "SELECT old." + COLUMN_ITEM_ID +
                        " FROM " + TABLE_INVENTORY + " old " +
                        "LEFT JOIN " + TABLE_PRODUCTS + " p " +
                        "ON old." + COLUMN_ITEM_ID +
                        " = p." + COLUMN_PRODUCT_ID + " " +
                        "WHERE p." + COLUMN_PRODUCT_ID + " IS NULL " +
                        "OR old." + COLUMN_ITEM_NAME +
                        " != p." + COLUMN_PRODUCT_NAME,
                null
        )) {
            if (cursor.moveToFirst()) {
                throw new SQLiteException(
                        "Inventory migration failed: product names do not match"
                );
            }
        }

        // Remove the old table after its records have been copied.
        db.execSQL("DROP TABLE " + TABLE_INVENTORY);

        // Rename the replacement table to the original inventory table name.
        db.execSQL(
                "ALTER TABLE inventory_new RENAME TO " + TABLE_INVENTORY
        );

        // Verify that all existing inventory records were preserved.
        try (Cursor cursor = db.rawQuery(
                "PRAGMA foreign_key_check",
                null
        )) {
            if (cursor.moveToFirst()) {
                throw new SQLiteException(
                        "Inventory migration failed foreign key validation"
                );
            }
        }

        // Check the integrity of the migrated database.
        try (Cursor cursor = db.rawQuery(
                "PRAGMA integrity_check",
                null
        )) {
            if (!cursor.moveToFirst() ||
                    !"ok".equalsIgnoreCase(cursor.getString(0))) {
                throw new SQLiteException(
                        "Inventory migration failed database integrity check"
                );
            }
        }

        // Create the stock transaction history table.
        db.execSQL(
                "CREATE TABLE " + TABLE_STOCK_TRANSACTIONS + " (" +
                        COLUMN_TRANSACTION_ID + " INTEGER PRIMARY KEY AUTOINCREMENT, " +
                        COLUMN_TRANSACTION_INVENTORY_ID + " INTEGER NOT NULL, " +
                        COLUMN_TRANSACTION_USER_ID + " INTEGER, " +
                        COLUMN_TRANSACTION_TYPE + " TEXT NOT NULL " +
                        "CHECK (" + COLUMN_TRANSACTION_TYPE +
                        " IN ('ADD', 'REMOVE', 'TRANSFER_OUT', 'TRANSFER_IN', 'ADJUST')), " +
                        COLUMN_TRANSACTION_QUANTITY + " INTEGER NOT NULL " +
                        "CHECK (" + COLUMN_TRANSACTION_QUANTITY + " > 0), " +
                        COLUMN_TRANSACTION_DATE + " INTEGER NOT NULL, " +
                        "FOREIGN KEY (" + COLUMN_TRANSACTION_INVENTORY_ID + ") " +
                        "REFERENCES " + TABLE_INVENTORY + "(" + COLUMN_ITEM_ID + "), " +
                        "FOREIGN KEY (" + COLUMN_TRANSACTION_USER_ID + ") " +
                        "REFERENCES " + TABLE_USERS + "(" + COLUMN_USER_ID + "))"
        );
    }

    // Upgrades the database to Version 3 while preserving existing data.
    private void migrateToVersion3(SQLiteDatabase db) {

        // Create the supplier table.
        db.execSQL(getSupplierTableSql());

        // Add optional brand information to existing products.
        db.execSQL(
                "ALTER TABLE " + TABLE_PRODUCTS +
                        " ADD COLUMN " + COLUMN_BRAND + " TEXT"
        );

        // Establish the relationship between products and suppliers.
        db.execSQL(
                "ALTER TABLE " + TABLE_PRODUCTS +
                        " ADD COLUMN " + COLUMN_SUPPLIER_REF_ID +
                        " INTEGER REFERENCES " + TABLE_SUPPLIERS +
                        "(" + COLUMN_SUPPLIER_ID + ") ON DELETE SET NULL"
        );

        // Check for duplicate barcodes before creating the unique index.
        try (Cursor cursor = db.rawQuery(
                "SELECT " + COLUMN_BARCODE +
                        " FROM " + TABLE_PRODUCTS +
                        " WHERE " + COLUMN_BARCODE + " IS NOT NULL" +
                        " AND " + COLUMN_BARCODE + " != ''" +
                        " GROUP BY " + COLUMN_BARCODE +
                        " HAVING COUNT(*) > 1",
                null
        )) {
            if (cursor.moveToFirst()) {
                throw new SQLiteException(
                        "Version 3 migration failed: duplicate product barcodes"
                );
            }
        }

        // Create database indexes.
        createDatabaseIndexes(db);

        // Verify foreign key relationships.
        try (Cursor cursor = db.rawQuery(
                "PRAGMA foreign_key_check",
                null
        )) {
            if (cursor.moveToFirst()) {
                throw new SQLiteException(
                        "Version 3 migration failed foreign key validation"
                );
            }
        }

        // Verify database integrity.
        try (Cursor cursor = db.rawQuery(
                "PRAGMA integrity_check",
                null
        )) {
            if (!cursor.moveToFirst() ||
                    !"ok".equalsIgnoreCase(cursor.getString(0))) {
                throw new SQLiteException(
                        "Version 3 migration failed database integrity check"
                );
            }
        }
    }

    // Converts existing plaintext passwords into secure password hashes.
    private void migrateToVersion4(SQLiteDatabase db) {

        // Enable secure deletion to reduce residual plaintext data.
        try (Cursor cursor = db.rawQuery(
                "PRAGMA secure_delete = ON",
                null
        )) {
            if (!cursor.moveToFirst() || cursor.getInt(0) != 1) {
                throw new SQLiteException(
                        "Unable to enable secure deletion"
                );
            }
        }

        ArrayList<Long> userIds = new ArrayList<>();
        ArrayList<String> passwordHashes = new ArrayList<>();

        // Retrieve existing user credentials.
        try (Cursor cursor = db.query(
                TABLE_USERS,
                new String[]{
                        COLUMN_USER_ID,
                        COLUMN_PASSWORD
                },
                null,
                null,
                null,
                null,
                null
        )) {

            while (cursor.moveToNext()) {

                long userId = cursor.getLong(0);
                String existingPassword = cursor.getString(1);

                // Generate a unique salted hash for each password.
                String passwordHash =
                        PasswordUtils.hashPassword(existingPassword);

                userIds.add(userId);
                passwordHashes.add(passwordHash);
            }
        }

        // Replace plaintext passwords with their secure hashes.
        for (int i = 0; i < userIds.size(); i++) {

            ContentValues values = new ContentValues();

            values.put(
                    COLUMN_PASSWORD,
                    passwordHashes.get(i)
            );

            int rowsUpdated = db.update(
                    TABLE_USERS,
                    values,
                    COLUMN_USER_ID + " = ?",
                    new String[]{
                            String.valueOf(userIds.get(i))
                    }
            );

            // Abort the migration if an account cannot be updated.
            if (rowsUpdated != 1) {
                throw new SQLiteException(
                        "Version 4 migration failed: password update unsuccessful"
                );
            }
        }

        // Verify database integrity after migration.
        try (Cursor cursor = db.rawQuery(
                "PRAGMA integrity_check",
                null
        )) {

            if (!cursor.moveToFirst() ||
                    !"ok".equalsIgnoreCase(cursor.getString(0))) {

                throw new SQLiteException(
                        "Version 4 migration failed database integrity check"
                );
            }
        }
    }

    // Creates the database tables the first time the app is run.
    @Override
    public void onCreate(SQLiteDatabase db) {

        String createUsersTable =
                "CREATE TABLE " + TABLE_USERS + " (" +
                        COLUMN_USER_ID + " INTEGER PRIMARY KEY AUTOINCREMENT, " +
                        COLUMN_USERNAME + " TEXT UNIQUE NOT NULL, " +
                        COLUMN_PASSWORD + " TEXT NOT NULL)";

        String createProductsTable =
                "CREATE TABLE " + TABLE_PRODUCTS + " (" +
                        COLUMN_PRODUCT_ID + " INTEGER PRIMARY KEY AUTOINCREMENT, " +
                        COLUMN_PRODUCT_NAME + " TEXT NOT NULL, " +
                        COLUMN_BARCODE + " TEXT, " +
                        COLUMN_BRAND + " TEXT, " +
                        COLUMN_SUPPLIER_REF_ID + " INTEGER, " +
                        "FOREIGN KEY (" + COLUMN_SUPPLIER_REF_ID + ") " +
                        "REFERENCES " + TABLE_SUPPLIERS + "(" +
                        COLUMN_SUPPLIER_ID + ") ON DELETE SET NULL)";

        String createUpdatedInventoryTable =
                getInventoryTableSql(TABLE_INVENTORY);

        String createStockTransactionsTable =
                "CREATE TABLE " + TABLE_STOCK_TRANSACTIONS + " (" +
                        COLUMN_TRANSACTION_ID + " INTEGER PRIMARY KEY AUTOINCREMENT, " +
                        COLUMN_TRANSACTION_INVENTORY_ID + " INTEGER NOT NULL, " +
                        COLUMN_TRANSACTION_USER_ID + " INTEGER, " +
                        COLUMN_TRANSACTION_TYPE + " TEXT NOT NULL " +
                        "CHECK (" + COLUMN_TRANSACTION_TYPE +
                        " IN ('ADD', 'REMOVE', 'TRANSFER_OUT', 'TRANSFER_IN', 'ADJUST')), " +
                        COLUMN_TRANSACTION_QUANTITY + " INTEGER NOT NULL " +
                        "CHECK (" + COLUMN_TRANSACTION_QUANTITY + " > 0), " +
                        COLUMN_TRANSACTION_DATE + " INTEGER NOT NULL, " +
                        "FOREIGN KEY (" + COLUMN_TRANSACTION_INVENTORY_ID + ") " +
                        "REFERENCES " + TABLE_INVENTORY + "(" + COLUMN_ITEM_ID + "), " +
                        "FOREIGN KEY (" + COLUMN_TRANSACTION_USER_ID + ") " +
                        "REFERENCES " + TABLE_USERS + "(" + COLUMN_USER_ID + "))";

        db.execSQL(createUsersTable);
        db.execSQL(getSupplierTableSql());
        db.execSQL(createProductsTable);
        db.execSQL(createUpdatedInventoryTable);
        db.execSQL(createStockTransactionsTable);

        createDatabaseIndexes(db);
    }

    // Upgrades the database while preserving existing data.
    @Override
    public void onUpgrade(
            SQLiteDatabase db,
            int oldVersion,
            int newVersion) {

        if (oldVersion < 2 && newVersion >= 2) {
            migrateToVersion2(db);
        }

        if (oldVersion < 3 && newVersion >= 3) {
            migrateToVersion3(db);
        }

        if (oldVersion < 4 && newVersion >= 4) {
            migrateToVersion4(db);
        }
    }

    // Adds a new user account with a securely hashed password.
    public boolean addUser(String username, String password) {

        // Reject missing usernames or passwords.
        if (username == null || username.trim().isEmpty() ||
                password == null || password.isEmpty()) {
            return false;
        }

        // Generate a salted password hash.
        String passwordHash = PasswordUtils.hashPassword(password);

        SQLiteDatabase db = getWritableDatabase();

        ContentValues values = new ContentValues();

        values.put(COLUMN_USERNAME, username);
        values.put(COLUMN_PASSWORD, passwordHash);

        long result = db.insert(
                TABLE_USERS,
                null,
                values
        );

        return result != -1;
    }

    // Verifies login credentials and establishes an authenticated session.
    public boolean checkUser(String username, String password) {

        // Clear any previous session before authenticating.
        SessionManager.clearSession();

        // Reject missing login credentials.
        if (username == null || username.trim().isEmpty() ||
                password == null || password.isEmpty()) {
            return false;
        }

        SQLiteDatabase db = getReadableDatabase();

        // Retrieve the user's ID, username, and stored password hash.
        try (Cursor cursor = db.query(
                TABLE_USERS,
                new String[]{
                        COLUMN_USER_ID,
                        COLUMN_USERNAME,
                        COLUMN_PASSWORD
                },
                COLUMN_USERNAME + " = ?",
                new String[]{username},
                null,
                null,
                null,
                "1"
        )) {

            // Reject usernames that do not exist.
            if (!cursor.moveToFirst()) {
                return false;
            }

            long userId = cursor.getLong(0);
            String storedUsername = cursor.getString(1);
            String storedPassword = cursor.getString(2);

            // Reject incorrect passwords.
            if (!PasswordUtils.verifyPassword(password, storedPassword)) {
                return false;
            }

            // Establish the session only after successful authentication.
            SessionManager.startSession(userId, storedUsername);

            return true;
        }
    }

    // Finds an existing supplier by name.
    private long findSupplierByName(SQLiteDatabase db, String supplierName) {

        try (Cursor cursor = db.query(
                TABLE_SUPPLIERS,
                new String[]{COLUMN_SUPPLIER_ID},
                COLUMN_SUPPLIER_NAME + " = ? COLLATE NOCASE",
                new String[]{supplierName.trim()},
                null,
                null,
                null,
                "1")) {

            if (cursor.moveToFirst()) {
                return cursor.getLong(0);
            }
        }

        return -1;
    }

    // Finds an existing supplier or creates a new supplier.
    private long getOrCreateSupplier(SQLiteDatabase db, String supplierName) {

        if (supplierName == null || supplierName.trim().isEmpty()) {
            return -1;
        }

        long supplierId = findSupplierByName(db, supplierName);

        if (supplierId != -1) {
            return supplierId;
        }

        ContentValues values = new ContentValues();
        values.put(COLUMN_SUPPLIER_NAME, supplierName.trim());

        return db.insert(TABLE_SUPPLIERS, null, values);
    }

    // Retrieves all suppliers in alphabetical order.
    public Cursor getAllSuppliers() {

        SQLiteDatabase db = getReadableDatabase();

        return db.query(
                TABLE_SUPPLIERS,
                null,
                null,
                null,
                null,
                null,
                COLUMN_SUPPLIER_NAME + " COLLATE NOCASE ASC"
        );
    }

    // Maintains compatibility with existing inventory entry functionality.
    public boolean addInventoryItemV2(
            String itemName,
            String barcode,
            String category,
            int quantity,
            Integer reorderThreshold) {

        return addInventoryItemV2(
                itemName,
                barcode,
                category,
                quantity,
                reorderThreshold,
                null,
                null
        );
    }

    // Adds inventory with optional brand and supplier information.
    public boolean addInventoryItemV2(
            String itemName,
            String barcode,
            String category,
            int quantity,
            Integer reorderThreshold,
            String brand,
            String supplierName) {

        // Require an authenticated user before modifying inventory.
        long userId = SessionManager.getCurrentUserId();

        if (!SessionManager.isLoggedIn() || userId <= 0) {
            return false;
        }

        // Validate inventory information before saving.
        if (itemName == null || itemName.trim().isEmpty()) {
            return false;
        }

        // Only allow the five supported salon inventory categories.
        if (category == null ||
                !(category.equals("Hair Color") ||
                        category.equals("Toner") ||
                        category.equals("Supplies") ||
                        category.equals("Retail") ||
                        category.equals("BackBar"))) {
            return false;
        }

        if (quantity < 0) {
            return false;
        }

        if (reorderThreshold != null && reorderThreshold < 0) {
            return false;
        }

        SQLiteDatabase db = getWritableDatabase();

        // Start a transaction so both records can be saved together.
        db.beginTransaction();

        try {

            // Prepare the product information.
            ContentValues productValues = new ContentValues();
            productValues.put(COLUMN_PRODUCT_NAME, itemName.trim());

            // Store optional brand information.
            if (brand != null && !brand.trim().isEmpty()) {
                productValues.put(COLUMN_BRAND, brand.trim());
            }

            if (barcode != null && !barcode.trim().isEmpty()) {
                productValues.put(COLUMN_BARCODE, barcode.trim());
            } else {
                productValues.putNull(COLUMN_BARCODE);
            }

            // Check whether this product already exists.
            long productId = findExistingProduct(
                    db,
                    itemName,
                    barcode
            );

            // Create the product only if it does not already exist.
            if (productId == -1) {

                // Associate the product with a supplier when provided.
                if (supplierName != null && !supplierName.trim().isEmpty()) {

                    long supplierId = getOrCreateSupplier(db, supplierName);

                    if (supplierId == -1) {
                        return false;
                    }

                    productValues.put(COLUMN_SUPPLIER_REF_ID, supplierId);
                }

                productId = db.insert(
                        TABLE_PRODUCTS,
                        null,
                        productValues
                );

                if (productId == -1) {
                    return false;
                }
            }

            // Prevent duplicate inventory entries in the same category.
            try (Cursor cursor = db.query(
                    TABLE_INVENTORY,
                    new String[]{COLUMN_ITEM_ID},
                    COLUMN_PRODUCT_REF_ID + " = ? AND " +
                            COLUMN_CATEGORY + " = ?",
                    new String[]{
                            String.valueOf(productId),
                            category
                    },
                    null,
                    null,
                    null
            )) {
                if (cursor.moveToFirst()) {
                    return false;
                }
            }

            // Prepare the inventory record.
            ContentValues inventoryValues = new ContentValues();

            inventoryValues.put(COLUMN_PRODUCT_REF_ID, productId);
            inventoryValues.put(COLUMN_CATEGORY, category);
            inventoryValues.put(COLUMN_QUANTITY, quantity);

            if (reorderThreshold != null) {
                inventoryValues.put(COLUMN_REORDER_THRESHOLD, reorderThreshold);
            } else {
                inventoryValues.putNull(COLUMN_REORDER_THRESHOLD);
            }

            // Insert the inventory record linked to the product.
            long inventoryId = db.insert(
                    TABLE_INVENTORY,
                    null,
                    inventoryValues
            );

            // Stop if the inventory record could not be saved.
            if (inventoryId == -1) {
                return false;
            }

            // Record the initial stock when the quantity is greater than zero.
            if (quantity > 0) {
                if (!recordStockTransaction(
                        db,
                        inventoryId,
                        userId,
                        "ADD",
                        quantity)) {
                    return false;
                }
            }

            // Commit both inserts only after they succeed.
            db.setTransactionSuccessful();
            return true;

        } finally {
            // Roll back automatically if the transaction was not successful.
            db.endTransaction();
        }
    }

    // Retrieves all inventory records with product and supplier details.
    public Cursor getAllInventoryItems() {

        SQLiteDatabase db = getReadableDatabase();

        String query =
                "SELECT i." + COLUMN_ITEM_ID + " AS " + COLUMN_ITEM_ID + ", " +
                        "p." + COLUMN_PRODUCT_NAME + " AS " + COLUMN_ITEM_NAME + ", " +
                        "i." + COLUMN_QUANTITY + ", " +
                        "i." + COLUMN_CATEGORY + ", " +
                        "i." + COLUMN_REORDER_THRESHOLD + ", " +
                        "p." + COLUMN_BARCODE + ", " +
                        "p." + COLUMN_BRAND + ", " +
                        "p." + COLUMN_SUPPLIER_REF_ID + ", " +
                        "s." + COLUMN_SUPPLIER_NAME + " " +
                        "FROM " + TABLE_INVENTORY + " i " +
                        "INNER JOIN " + TABLE_PRODUCTS + " p " +
                        "ON i." + COLUMN_PRODUCT_REF_ID + " = p." + COLUMN_PRODUCT_ID + " " +
                        "LEFT JOIN " + TABLE_SUPPLIERS + " s " +
                        "ON p." + COLUMN_SUPPLIER_REF_ID + " = s." + COLUMN_SUPPLIER_ID + " " +
                        "ORDER BY p." + COLUMN_PRODUCT_NAME + " COLLATE NOCASE ASC";

        return db.rawQuery(query, null);
    }

    // Retrieves a single inventory record with its product and supplier details.
    public Cursor getInventoryItemById(int itemId) {

        SQLiteDatabase db = getReadableDatabase();

        String query =
                "SELECT i." + COLUMN_ITEM_ID + " AS " + COLUMN_ITEM_ID + ", " +
                        "p." + COLUMN_PRODUCT_NAME + " AS " + COLUMN_ITEM_NAME + ", " +
                        "i." + COLUMN_QUANTITY + ", " +
                        "i." + COLUMN_CATEGORY + ", " +
                        "i." + COLUMN_REORDER_THRESHOLD + ", " +
                        "p." + COLUMN_BARCODE + ", " +
                        "p." + COLUMN_BRAND + ", " +
                        "p." + COLUMN_SUPPLIER_REF_ID + ", " +
                        "s." + COLUMN_SUPPLIER_NAME + " " +
                        "FROM " + TABLE_INVENTORY + " i " +
                        "INNER JOIN " + TABLE_PRODUCTS + " p " +
                        "ON i." + COLUMN_PRODUCT_REF_ID + " = p." + COLUMN_PRODUCT_ID + " " +
                        "LEFT JOIN " + TABLE_SUPPLIERS + " s " +
                        "ON p." + COLUMN_SUPPLIER_REF_ID + " = s." + COLUMN_SUPPLIER_ID + " " +
                        "WHERE i." + COLUMN_ITEM_ID + " = ?";

        return db.rawQuery(
                query,
                new String[]{String.valueOf(itemId)}
        );
    }

    // Updates product information and the inventory reorder threshold.
    public boolean updateInventoryDetails(
            int itemId,
            String itemName,
            String barcode,
            String brand,
            String supplierName,
            Integer reorderThreshold) {

        // Validate the inventory ID and required product name.
        if (itemId <= 0 ||
                itemName == null ||
                itemName.trim().isEmpty()) {
            return false;
        }

        // Reject negative reorder thresholds.
        if (reorderThreshold != null && reorderThreshold < 0) {
            return false;
        }

        SQLiteDatabase db = getWritableDatabase();

        // Keep product and inventory updates in one transaction.
        db.beginTransaction();

        try {

            long productId;

            // Find the product associated with the inventory record.
            try (Cursor cursor = db.query(
                    TABLE_INVENTORY,
                    new String[]{COLUMN_PRODUCT_REF_ID},
                    COLUMN_ITEM_ID + " = ?",
                    new String[]{String.valueOf(itemId)},
                    null,
                    null,
                    null
            )) {

                if (!cursor.moveToFirst()) {
                    return false;
                }

                productId = cursor.getLong(0);
            }

            // Normalize optional barcode information.
            String normalizedBarcode =
                    barcode == null ? "" : barcode.trim();

            // Prevent a barcode from being assigned to another product.
            if (!normalizedBarcode.isEmpty()) {

                try (Cursor cursor = db.query(
                        TABLE_PRODUCTS,
                        new String[]{COLUMN_PRODUCT_ID},
                        COLUMN_BARCODE + " = ? AND " +
                                COLUMN_PRODUCT_ID + " != ?",
                        new String[]{
                                normalizedBarcode,
                                String.valueOf(productId)
                        },
                        null,
                        null,
                        null
                )) {

                    if (cursor.moveToFirst()) {
                        return false;
                    }
                }

            } else {

                // Prevent duplicate product identities without barcodes.
                try (Cursor cursor = db.query(
                        TABLE_PRODUCTS,
                        new String[]{COLUMN_PRODUCT_ID},
                        COLUMN_PRODUCT_NAME + " = ? COLLATE NOCASE AND " +
                                COLUMN_PRODUCT_ID + " != ? AND (" +
                                COLUMN_BARCODE + " IS NULL OR " +
                                COLUMN_BARCODE + " = '')",
                        new String[]{
                                itemName.trim(),
                                String.valueOf(productId)
                        },
                        null,
                        null,
                        null
                )) {

                    if (cursor.moveToFirst()) {
                        return false;
                    }
                }
            }

            // Prepare updated product information.
            ContentValues productValues = new ContentValues();

            productValues.put(
                    COLUMN_PRODUCT_NAME,
                    itemName.trim()
            );

            if (normalizedBarcode.isEmpty()) {
                productValues.putNull(COLUMN_BARCODE);
            } else {
                productValues.put(
                        COLUMN_BARCODE,
                        normalizedBarcode
                );
            }

            // Update or remove optional brand information.
            if (brand == null || brand.trim().isEmpty()) {
                productValues.putNull(COLUMN_BRAND);
            } else {
                productValues.put(
                        COLUMN_BRAND,
                        brand.trim()
                );
            }

            // Update or remove the supplier association.
            if (supplierName == null ||
                    supplierName.trim().isEmpty()) {

                productValues.putNull(COLUMN_SUPPLIER_REF_ID);

            } else {

                long supplierId =
                        getOrCreateSupplier(db, supplierName);

                if (supplierId == -1) {
                    return false;
                }

                productValues.put(
                        COLUMN_SUPPLIER_REF_ID,
                        supplierId
                );
            }

            // Update the associated product record.
            int productsUpdated = db.update(
                    TABLE_PRODUCTS,
                    productValues,
                    COLUMN_PRODUCT_ID + " = ?",
                    new String[]{String.valueOf(productId)}
            );

            if (productsUpdated != 1) {
                return false;
            }

            // Prepare the inventory-specific reorder threshold.
            ContentValues inventoryValues = new ContentValues();

            if (reorderThreshold == null) {
                inventoryValues.putNull(COLUMN_REORDER_THRESHOLD);
            } else {
                inventoryValues.put(
                        COLUMN_REORDER_THRESHOLD,
                        reorderThreshold
                );
            }

            // Update the selected inventory record.
            int inventoryUpdated = db.update(
                    TABLE_INVENTORY,
                    inventoryValues,
                    COLUMN_ITEM_ID + " = ?",
                    new String[]{String.valueOf(itemId)}
            );

            if (inventoryUpdated != 1) {
                return false;
            }

            // Commit only after both updates succeed.
            db.setTransactionSuccessful();
            return true;

        } catch (SQLiteException e) {

            // Prevent database errors from crashing the application.
            return false;

        } finally {

            // Roll back unsuccessful updates automatically.
            db.endTransaction();
        }
    }

    // Updates the quantity for a single inventory item.
    public boolean updateInventoryQuantity(
            int itemId,
            int newQuantity) {

        // Require an authenticated user before adjusting stock.
        long userId = SessionManager.getCurrentUserId();

        if (!SessionManager.isLoggedIn() || userId <= 0) {
            return false;
        }

        // Reject invalid inventory IDs.
        if (itemId <= 0) {
            return false;
        }

        // Inventory quantities cannot be negative.
        if (newQuantity < 0) {
            return false;
        }

        SQLiteDatabase db = getWritableDatabase();

        // Begin an atomic stock update.
        db.beginTransaction();

        try {

            // Read the current quantity before changing it.
            int oldQuantity;

            try (Cursor cursor = db.query(
                    TABLE_INVENTORY,
                    new String[]{COLUMN_QUANTITY},
                    COLUMN_ITEM_ID + " = ?",
                    new String[]{String.valueOf(itemId)},
                    null,
                    null,
                    null
            )) {
                if (!cursor.moveToFirst()) {
                    return false;
                }

                oldQuantity = cursor.getInt(0);
            }

            // Calculate how much the inventory quantity changed.
            long quantityDifference = (long) newQuantity - oldQuantity;

            // No database update is needed if the quantity is unchanged.
            if (quantityDifference == 0) {
                db.setTransactionSuccessful();
                return true;
            }

            // Determine whether stock was added or removed.
            String transactionType =
                    quantityDifference > 0 ? "ADD" : "REMOVE";

            // Record the number of items changed.
            long transactionQuantity = Math.abs(quantityDifference);

            // Ensure the transaction quantity fits in an integer.
            if (transactionQuantity > Integer.MAX_VALUE) {
                return false;
            }

            int stockChangeAmount = (int) transactionQuantity;

            ContentValues values = new ContentValues();
            values.put(COLUMN_QUANTITY, newQuantity);

            int rowsUpdated = db.update(
                    TABLE_INVENTORY,
                    values,
                    COLUMN_ITEM_ID + " = ?",
                    new String[]{String.valueOf(itemId)}
            );

            if (rowsUpdated > 0) {
                // Record the stock change before committing.
                boolean transactionRecorded = recordStockTransaction(
                        db,
                        itemId,
                        userId,
                        transactionType,
                        stockChangeAmount
                );

                if (!transactionRecorded) {
                    return false;
                }

                db.setTransactionSuccessful();
                return true;
            }

            return false;

        } finally {
            // Always close the transaction.
            db.endTransaction();
        }
    }

    public boolean applyBatchStockChanges(
            java.util.List<BatchStockChange> changes) {

        // Require an authenticated user before processing batch updates.
        long userId = SessionManager.getCurrentUserId();

        if (!SessionManager.isLoggedIn() || userId <= 0) {
            return false;
        }

        if (changes == null || changes.isEmpty()) {
            return false;
        }

        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();

        try {
            // Validate every change before updating the database.
            java.util.HashSet<Integer> inventoryIds = new java.util.HashSet<>();

            for (BatchStockChange change : changes) {

                // Reject null entries and invalid inventory IDs.
                if (change == null || change.inventoryId <= 0) {
                    return false;
                }

                // Prevent the same inventory item from appearing twice.
                if (!inventoryIds.add(change.inventoryId)) {
                    return false;
                }

                // Reject adjustments that would make no change.
                if (change.quantityChange == 0) {
                    return false;
                }
            }

            // Verify that every inventory item exists and has enough stock.
            for (BatchStockChange change : changes) {

                int currentQuantity;

                try (Cursor cursor = db.query(
                        TABLE_INVENTORY,
                        new String[]{COLUMN_QUANTITY},
                        COLUMN_ITEM_ID + " = ?",
                        new String[]{String.valueOf(change.inventoryId)},
                        null,
                        null,
                        null
                )) {

                    // Reject inventory items that do not exist.
                    if (!cursor.moveToFirst()) {
                        return false;
                    }

                    currentQuantity = cursor.getInt(0);
                }

                // Use long to prevent integer overflow during calculations.
                long newQuantity =
                        (long) currentQuantity + change.quantityChange;

                // Reject negative quantities or values exceeding integer limits.
                if (newQuantity < 0 || newQuantity > Integer.MAX_VALUE) {
                    return false;
                }
            }

            // Apply each validated stock adjustment.
            for (BatchStockChange change : changes) {

                int currentQuantity;

                try (Cursor cursor = db.query(
                        TABLE_INVENTORY,
                        new String[]{COLUMN_QUANTITY},
                        COLUMN_ITEM_ID + " = ?",
                        new String[]{String.valueOf(change.inventoryId)},
                        null,
                        null,
                        null
                )) {
                    if (!cursor.moveToFirst()) {
                        return false;
                    }

                    currentQuantity = cursor.getInt(0);
                }

                int newQuantity = (int) (
                        (long) currentQuantity + change.quantityChange
                );

                ContentValues values = new ContentValues();
                values.put(COLUMN_QUANTITY, newQuantity);

                int rowsUpdated = db.update(
                        TABLE_INVENTORY,
                        values,
                        COLUMN_ITEM_ID + " = ?",
                        new String[]{String.valueOf(change.inventoryId)}
                );

                if (rowsUpdated != 1) {
                    return false;
                }

                String transactionType =
                        change.quantityChange > 0 ? "ADD" : "REMOVE";

                long changeAmount = Math.abs((long) change.quantityChange);

                if (changeAmount > Integer.MAX_VALUE) {
                    return false;
                }

                boolean recorded = recordStockTransaction(
                        db,
                        change.inventoryId,
                        userId,
                        transactionType,
                        (int) changeAmount
                );

                if (!recorded) {
                    return false;
                }
            }

            // Commit only after every update and history record succeeds.
            db.setTransactionSuccessful();
            return true;
        } finally {
            db.endTransaction();
        }
    }

    private boolean recordStockTransaction(
            SQLiteDatabase db,
            long inventoryId,
            Long userId,
            String transactionType,
            int quantity) {

        ContentValues values = new ContentValues();

        values.put(COLUMN_TRANSACTION_INVENTORY_ID, inventoryId);

        if (userId != null) {
            values.put(COLUMN_TRANSACTION_USER_ID, userId);
        } else {
            values.putNull(COLUMN_TRANSACTION_USER_ID);
        }

        values.put(COLUMN_TRANSACTION_TYPE, transactionType);
        values.put(COLUMN_TRANSACTION_QUANTITY, quantity);
        values.put(COLUMN_TRANSACTION_DATE, System.currentTimeMillis());

        long result = db.insert(
                TABLE_STOCK_TRANSACTIONS,
                null,
                values
        );

        return result != -1;
    }

    // Retrieves stock transaction history with product and user information.
    public Cursor getTransactionHistory() {

        SQLiteDatabase db = getReadableDatabase();

        String query =
                "SELECT t." + COLUMN_TRANSACTION_ID + " AS transaction_id, " +
                        "p." + COLUMN_PRODUCT_NAME + " AS product_name, " +
                        "i." + COLUMN_CATEGORY + " AS category, " +
                        "p." + COLUMN_BARCODE + " AS barcode, " +
                        "t." + COLUMN_TRANSACTION_TYPE + " AS transaction_type, " +
                        "t." + COLUMN_TRANSACTION_QUANTITY + " AS quantity, " +
                        "t." + COLUMN_TRANSACTION_DATE + " AS transaction_date, " +
                        "t." + COLUMN_TRANSACTION_USER_ID + " AS user_id, " +
                        "COALESCE(u." + COLUMN_USERNAME +
                        ", 'Unknown') AS performed_by " +

                        "FROM " + TABLE_STOCK_TRANSACTIONS + " t " +

                        "INNER JOIN " + TABLE_INVENTORY + " i " +
                        "ON t." + COLUMN_TRANSACTION_INVENTORY_ID +
                        " = i." + COLUMN_ITEM_ID + " " +

                        "INNER JOIN " + TABLE_PRODUCTS + " p " +
                        "ON i." + COLUMN_PRODUCT_REF_ID +
                        " = p." + COLUMN_PRODUCT_ID + " " +

                        "LEFT JOIN " + TABLE_USERS + " u " +
                        "ON t." + COLUMN_TRANSACTION_USER_ID +
                        " = u." + COLUMN_USER_ID + " " +

                        "ORDER BY t." + COLUMN_TRANSACTION_DATE + " DESC, " +
                        "t." + COLUMN_TRANSACTION_ID + " DESC";

        return db.rawQuery(query, null);
    }

    private HashMap<Integer, Integer> getUsageForLast30Days() {
        HashMap<Integer, Integer> usageByInventoryId = new HashMap<>();

        SQLiteDatabase db = getReadableDatabase();

        long cutoffTime = System.currentTimeMillis()
                - (USAGE_ANALYSIS_DAYS * MILLIS_PER_DAY);

        String query =
                "SELECT " + COLUMN_TRANSACTION_INVENTORY_ID + ", " +
                        "SUM(" + COLUMN_TRANSACTION_QUANTITY + ") " +
                        "FROM " + TABLE_STOCK_TRANSACTIONS + " " +
                        "WHERE " + COLUMN_TRANSACTION_TYPE + " = ? " +
                        "AND " + COLUMN_TRANSACTION_DATE + " >= ? " +
                        "GROUP BY " + COLUMN_TRANSACTION_INVENTORY_ID;

        String[] selectionArgs = {
                "REMOVE",
                String.valueOf(cutoffTime)
        };

        try (Cursor cursor = db.rawQuery(query, selectionArgs)) {
            while (cursor.moveToNext()) {
                int inventoryId = cursor.getInt(0);
                long totalRemoved = cursor.getLong(1);

                int safeTotal = (int) Math.min(
                        totalRemoved,
                        Integer.MAX_VALUE
                );

                usageByInventoryId.put(inventoryId, safeTotal);
            }
        }

        return usageByInventoryId;
    }

    static double calculateAverageDailyUsage(int totalRemoved) {
        if (totalRemoved <= 0) {
            return 0.0;
        }

        return (double) totalRemoved / USAGE_ANALYSIS_DAYS;
    }

    static double calculateReorderPoint(
            double averageDailyUsage,
            int daysUntilNextSupplyRun,
            int safetyStock) {

        return (averageDailyUsage * daysUntilNextSupplyRun)
                + safetyStock;
    }

    static double calculateDaysRemaining(
            int currentQuantity,
            double averageDailyUsage) {

        if (averageDailyUsage <= 0) {
            return Double.POSITIVE_INFINITY;
        }

        return currentQuantity / averageDailyUsage;
    }

    static int calculateRecommendedQuantity(
            int currentQuantity,
            double reorderPoint) {

        double quantityNeeded = Math.ceil(
                reorderPoint - currentQuantity
        );

        // Recommend at least one unit when stock is completely empty.
        if (currentQuantity == 0) {
            quantityNeeded = Math.max(1, quantityNeeded);
        }

        if (quantityNeeded <= 0) {
            return 0;
        }

        return (int) Math.min(
                quantityNeeded,
                Integer.MAX_VALUE
        );
    }

    public ArrayList<ReorderRecommendation> getReorderRecommendations(
            int daysUntilNextSupplyRun,
            int safetyStock) {

        ArrayList<ReorderRecommendation> recommendations = new ArrayList<>();

        if (daysUntilNextSupplyRun < 0 || safetyStock < 0) {
            return recommendations;
        }

        HashMap<Integer, Integer> usageByInventoryId =
                getUsageForLast30Days();

        try (Cursor cursor = getAllInventoryItems()) {
            while (cursor.moveToNext()) {
                int inventoryId = cursor.getInt(
                        cursor.getColumnIndexOrThrow("id")
                );

                String productName = cursor.getString(
                        cursor.getColumnIndexOrThrow("item_name")
                );

                int currentQuantity = cursor.getInt(
                        cursor.getColumnIndexOrThrow("quantity")
                );

                Integer recordedUsage = usageByInventoryId.get(inventoryId);

                int totalRemoved = recordedUsage != null ? recordedUsage : 0;

                double averageDailyUsage =
                        calculateAverageDailyUsage(totalRemoved);

                double reorderPoint = calculateReorderPoint(
                        averageDailyUsage,
                        daysUntilNextSupplyRun,
                        safetyStock
                );

                double daysRemaining = calculateDaysRemaining(
                        currentQuantity,
                        averageDailyUsage
                );

                // Only recommend products that need restocking.
                if (currentQuantity < reorderPoint || currentQuantity == 0) {

                    int recommendedQuantity = calculateRecommendedQuantity(
                            currentQuantity,
                            reorderPoint
                    );

                    ReorderRecommendation recommendation =
                            new ReorderRecommendation(
                                    inventoryId,
                                    productName,
                                    currentQuantity,
                                    averageDailyUsage,
                                    reorderPoint,
                                    daysRemaining,
                                    recommendedQuantity
                            );

                    recommendations.add(recommendation);
                }
            }
        }

        // Sort recommendations by urgency.
        Collections.sort(recommendations, new Comparator<ReorderRecommendation>() {
            @Override
            public int compare(
                    ReorderRecommendation first,
                    ReorderRecommendation second) {

                // Out-of-stock products always come first.
                boolean firstOutOfStock = first.currentQuantity == 0;
                boolean secondOutOfStock = second.currentQuantity == 0;

                if (firstOutOfStock != secondOutOfStock) {
                    return firstOutOfStock ? -1 : 1;
                }

                // Products with fewer days remaining are more urgent.
                int daysComparison = Double.compare(
                        first.daysRemaining,
                        second.daysRemaining
                );

                if (daysComparison != 0) {
                    return daysComparison;
                }

                // Use product names to keep the order consistent.
                return first.productName.compareToIgnoreCase(
                        second.productName
                );
            }
        });

        return recommendations;
    }

    private long findExistingProduct(
            SQLiteDatabase db,
            String itemName,
            String barcode) {

        String normalizedBarcode =
                barcode == null ? "" : barcode.trim();

        String selection;
        String[] selectionArgs;

        if (!normalizedBarcode.isEmpty()) {
            selection = COLUMN_BARCODE + " = ?";
            selectionArgs = new String[]{normalizedBarcode};
        } else {
            selection = COLUMN_PRODUCT_NAME + " = ? COLLATE NOCASE " +
                    "AND (" + COLUMN_BARCODE + " IS NULL OR " +
                    COLUMN_BARCODE + " = '')";
            selectionArgs = new String[]{itemName.trim()};
        }

        try (Cursor cursor = db.query(
                TABLE_PRODUCTS,
                new String[]{COLUMN_PRODUCT_ID},
                selection,
                selectionArgs,
                null,
                null,
                COLUMN_PRODUCT_ID + " ASC",
                "1")) {

            if (cursor.moveToFirst()) {
                return cursor.getLong(0);
            }
        }

        return -1;
    }

    // Deletes a single inventory item.
    public boolean deleteInventoryItem(int itemId) {
        // Do not delete inventory that has stock transaction history.
        SQLiteDatabase readDb = getReadableDatabase();

        try (Cursor cursor = readDb.query(
                TABLE_STOCK_TRANSACTIONS,
                new String[]{COLUMN_TRANSACTION_ID},
                COLUMN_TRANSACTION_INVENTORY_ID + " = ?",
                new String[]{String.valueOf(itemId)},
                null,
                null,
                null,
                "1"
        )) {
            if (cursor.moveToFirst()) {
                return false;
            }
        }

        SQLiteDatabase db = getWritableDatabase();

        try {
            int rowsDeleted = db.delete(
                    TABLE_INVENTORY,
                    COLUMN_ITEM_ID + " = ?",
                    new String[]{String.valueOf(itemId)}
            );

            return rowsDeleted > 0;

        } catch (SQLiteException e) {
            // Prevent a database constraint error from crashing the app.
            return false;
        }
    }
}