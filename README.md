# WiFi Messenger 🌐📶

A fully native, decentralized peer-to-peer (P2P) messaging application for Android. It allows nearby Android smartphones to send and receive encrypted-style text messages securely **without internet access**, Wi-Fi routers, or mobile data plans.

Developed by **Jadid Mollik**.

---

## 🎯 Key Features and Design

-   **Zero-Internet Network Engine**: Engineered around the **Google Play Services Nearby Connections API** utilizing the `P2P_CLUSTER` topology strategy.
-   **Local SQLite Persistence**: Fully integrated with the Jetpack **Room Database** following the Repository Access Object Pattern to persist offline messaging history locally.
-   **Modern Dark Theme Layout**: Features a specialized deep Slate900 dark theme coupled with modern high-contrast Blue and Ice Blue Material 3 tokens.
-   **WhatsApp-Style Conversations**: Dynamic conversational bubble layouts showing send statuses, customizable peer profiles, and localized temporal timestamps.
-   **Local Profile Cache**: Features localized username caching via `SharedPreferences` to secure profile persistence between sessions.
-   **Dynamic Permissions**: Custom Android runtime permissions check and guide panel for Android 12, 13, and below.

---

## 🏗️ Technology Stack

-   **Language**: Kotlin (100% Native)
-   **UI Framework**: Jetpack Compose (Material Design 3)
-   **P2P Layer**: Google Play Services Nearby (Connections API)
-   **Database**: Room Persistence Library (KSP based)
-   **Build System**: Gradle Kotlin DSL (.gradle.kts)
-   **Minimum SDK**: 26 (Android 8.0 Oreo)
-   **Target SDK**: 36 (Android 16 preview / latest stable)

---

## 🔌 Core Concepts

### 1. NearbyManager
Abstracts all low-level Bluetooth and Local P2P Wi-Fi handshakes:
-   **Advertiser (Broadcaster)**: Starts a local cluster service, advertising itself as a peer ready to receive links.
-   **Discoverer (Scanner)**: Scans for active broadcast packets around of the same service ID.
-   **Automatic Handshake**: Handshake connection keys are automatically verified and established for both devices, moving seamlessly from the Setup screen to the WhatsApp-style Chat stream.

### 2. Message Persistence
Messages are persisted in the local Room SQLite container:
-   `MessageEntity`: Table schemas representing text body, sender's tag, device identifier, sent/received flag, and millisecond timestamps.
-   `MessageDao` & `MessageRepository`: Clean abstract query layer supplying hot, reactive `Flow<List<MessageEntity>>` instances to Compose screens.

---

## 📱 How to Build and Run

### Prerequisites
1.  Two physical Android devices (minimum Android 8.0 / SDK 26) with working Bluetooth and Wi-Fi modules.
2.  Android Studio (Ladybug or newer).

### Step-by-Step Compilation
1.  Clone or export this project.
2.  Open the project in Android Studio.
3.  Let the Gradle sync complete.
4.  Run `gradle assembleDebug` or click `Run 'app'` inside Android Studio to install the APK on both devices.

---

## 🧪 How to Test Offline Mesh Messaging

Follow these steps to experience offline messaging:

1.  **Open WiFi Messenger** on both Phone A and Phone B.
2.  **Toggle Wi-Fi and Bluetooth ON** on both devices (no internet connection required—they can be completely disconnected from mobile data or home routers!).
3.  **Grant Access Permissions**: Tap "Grant Access Permissions" on the startup banner to allow Bluetooth scanning and nearby device locating.
4.  **Configure Profiles**:
    -   On Phone A, tap the edit icon next to the name, write a nickname (e.g. `Alice P2P`), and tap Check or press save.
    -   On Phone B, do the same (e.g. `Bob P2P`).
5.  **Broadcasting**:
    -   On **Phone A**, tap **Start Sharing**. The status indicator will pulse green, displaying `ADVERTISING`.
6.  **Discovery**:
    -   On **Phone B**, tap **Scan Peers**. The status indicator will show `DISCOVERING`.
7.  **Handshake Connection**:
    -   Within seconds, **Phone B** will show `Alice P2P` under the **Discovered Nodes** list.
    -   Tap **Tap to Connect** on Bob's device (Phone B) next to Alice's name.
    -   Both phones will automatically perform handshakes and transition into the **Immersive Chat Screen**.
8.  **Offline Chatting**:
    -   Type your message in the footer input box and tap **Send**.
    -   Messages are transmitted in milliseconds via secure byte payloads.
    -   Both devices will instantly update, showing custom bubble layouts with accurate formatting, sender names, and precise time stamps!
