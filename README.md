# OneGallery 📸

OneGallery is a highly polished, offline-first premium Android gallery application designed with a sophisticated dark aesthetic inspired by OnePlus design philosophies. Built natively with **Kotlin**, **Jetpack Compose**, and **Material Design 3 (M3)**, it merges clean, high-contrast visual structures with advanced AI and security engines.

---

## Key Features

### 1. 🔒 Private Safe & Locked Folder
Keep your sensitive media protected under lock and key. The application includes a custom-engineered private vault:
*   **4-Digit Secure Lock**: A high-fidelity, custom PIN dialpad complete with secure code indicators.
*   **Encrypted Local State**: Safe state management via encrypted-preference models keeping private items invisible from the primary view.

### 2. 🛡️ Advanced PIN Recovery via Security Question
Never worry about losing access to your private files again. OneGallery implements a comprehensive security question setup:
*   **Interactive Recovery Setup**: When creating a vault PIN, configure an extra security-recovery layer.
*   **Flexible Templates**: Choose from standard security question presets (such as childhood nickname, first pet name, first school) or compose a fully custom security challenge.
*   **Case-Insensitive Verification**: Smart recovery answers matching to handle capitalization errors gracefully.
*   **Zero-Loss Direct Reset**: Access the secure reset prompt directly from the PIN enter screen or trigger an identity-verified reset safely from the **Settings Menu**.

### 3. ✨ "A Year Ago Today" Memory Highlights
An elegantly-styled historical memory banner featuring:
*   **Collapsible OnePlus Accent Headers**: Quickly toggle memory visibility.
*   **Animated Transitions**: Employs Jetpack Compose's `AnimatedVisibility` for fluid entry and exit motions.
*   **Dramatic Ambient Gradient Overlays**: High-contrast, dark-faded photo banners with live auto-awesome sparkly design cues.

### 4. 🤖 Built-In Gemini AI Assistant
Direct, server-side Gemini intelligence integrated into your visual logs:
*   **AI Memory Insights**: Interact with an offline-capable visual assistant that analyzes memories.
*   **Intelligent Prompts**: Ask questions or search through categorizations using automated natural-language processors.

### 5. ⚙️ Gallery Settings & Customization
Tailor the application precisely to your hardware and visual taste:
*   **Animation Speed Tuning**: Custom system-wide transition and animation velocity adjustment sliders.
*   **Dynamic Theme Selection**: Switch aesthetics instantly between different premium profiles.
*   **Flexible Grid Control**: Adjust folder columns on-the-fly to optimize space on small-screen phones or wide-screen tablets.

---

## Architecture & Built-in Tech
*   **Language**: 100% Native Kotlin
*   **UI Framework**: Declarative Jetpack Compose (M3)
*   **State Management**: Flow, StateFlow, & Jetpack Architecture Components (`ViewModel`)
*   **Design System**: Custom OnePlus Dark palette with signature OnePlus Crimson Red accents
