# BusinessPocket

Offline Kotlin / Jetpack Compose bookkeeping for Android 9 and newer. MIT licensed. No ads or subscriptions.

## Moving from an earlier preview

The CI signing key was temporary. This preview has its own app ID so both versions can stay installed. In the old version open More, choose a backup password and export. Install the new APK from GitHub Releases. Open Backups on the welcome screen, enter the same password and restore the file. Verify the records before removing any app. The old PIN is restored too.

## Build

Use JDK 17, Android SDK 35 and Build Tools 34.0.0. Set ANDROID_HOME or configure sdk.dir in local.properties. Run `bash gradlew testDebugUnitTest assembleDebug`. The test APK is under app/build/outputs/apk/debug. Use Android Studio's signed APK workflow with your own key for distribution. Keep signing keys outside Git.

This independent build uses io.businesspocket.inventory and version 1.4.0 (6). Before updating another installation, verify its package ID, signing certificate, version code and database migration needs. Do not uninstall a previous app without exporting its data.

## Use

1. Create a business. Add products, unit costs, prices and quantities in Stock.
2. Select a percentage in Jars. In Sell, record a cash sale or a supplier payment. Previously issued invoices can still be viewed and settled from Activity.
3. Home shows lifetime sales and gross profit (sales less cost of goods sold). Supplier payments reduce register cash independently. Savings deposits transfer from the register. Tips are tracked separately. These are local records, with no transfer of real funds.
4. Sign in Sell before posting. Expand a row in Home → Activity to print or choose Save as PDF in Android Print. Supplier payments have a printable receipt and a separate non-negotiable check. No bank processing, VAT filing or certified fiscal register functionality.
5. In More set a PIN before enabling biometric unlock. Export password-encrypted backups regularly and before removing the app. Restore replaces every business and security settings. Keep the password and backed-up PIN. Enter a public GitHub owner/repository in More for on-demand release checks.

## Implementation and limits

Room stores an AES-GCM encrypted snapshot in chunks. The key is held by Android Keystore. PIN and biometric checks gate the UI. Backup encryption uses a separate PBKDF2-HMAC-SHA256 derived key. Each write serializes all books and signatures, intended for modest volumes. The app does not sync. Only manual update checks and release links need network access.

## Jars

Open Jars and select Savings or Tips. Drag across the glass to change the camera angle. Tap to shake. Each jar has its own optional goal, amount shortcuts and history of the last five movements. Automatic savings are credited when a sale is paid. A withdrawal cannot exceed the selected balance.

The renderer projects 3D glass surfaces and rotating coin cylinders onto Android Canvas. Physics runs in fixed steps with gravity and simplified contacts. Coin counts illustrate progress and cap at 96. Exact balances are stored in öre. Jar rendering and physics do not modify financial records.

## Deliveries and stock movements

In Sell → Supplier, enter the supplier and choose Add received product. Select a product or create one with a selling price. Enter the quantity and cost per unit. You can edit or remove lines before confirming. The payment equals the delivery total. The app records the payment and updated stock together. No funds are transferred. Restocking uses weighted-average unit cost rounded to the nearest öre. For expenses without a delivery choose Payment only.

In Stock → Take out, choose Quick sale to record an exact cash sale at the listed price, including profit, savings and a receipt. Choose Remove without sale for damage, samples or personal use. This logs the quantity and optional reason without changing sales, cash or savings. Both actions show remaining stock before confirmation.

## Finding records

Search Activity by receipt number, product, amount, supplier or payment note. In Stock, tap the low-stock filter to see products with three units or fewer. Inventory value uses cost, not the retail price.

## Device checks before deployment

Test a sale, an unpaid invoice followed by payment, switching businesses, a signed multipage PDF, backup restoration on another device, biometric cancellation and PIN fallback. Verify business records after restart and check low-storage behavior.
