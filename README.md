# BusinessPocket

Free offline Android register for testing with sample businesses in SEK. MIT licensed. No ads or account. Android 8+ with a current system WebView.

Add products and existing stock in Stock. Use Sell to record payments received elsewhere. Jars moves funds between wallet and savings. Set a percentage for the first savings jar. Drag across the illustrated jar to rotate the projected coin stack. Each coin represents a fraction of the target.

More → Suppliers records purchases on credit and signed payments. Receiving a delivery updates weighted unit costs. Profit estimates subtract cost of goods sold and recorded expenses. Paying down supplier debt and transferring savings do not count as expenses. Print from a transaction using Android Print or Save as PDF.

## Preview limitations

Internal tracking only. No bank connection, negotiable checks, tax reporting or certified fiscal receipts. Release checks open GitHub in your browser. Local WebView storage is limited and unencrypted, including signature images. Use sample signatures only. Clearing data or uninstalling loses all records. Debug builds may have different signing keys. No backups or migration yet.

## Build and test

Use JDK 17, Android SDK 35 and Gradle 8.9. Run `gradle assembleDebug`. Open src/main/assets/index.html in Chrome to test the interface separately. With Python Playwright and Chrome installed run `python smoke.py`. The app uses a Java WebView host with a local HTML canvas interface. GitHub Actions builds debug APKs on push.
