# Gem Case Backport

**[日本語](#日本語) | [English](#english)**

---

## 日本語

Minecraft 1.21.1 版 **Apotheosis** に存在するジェム専用ストレージ＆アップグレード設備 **「Gem Case（ジェムケース）」** を、**Minecraft 1.20.1 (Forge)** 環境へバックポートする Mod です。

### 動作環境・前提 Mod

* **Minecraft**: `1.20.1`
* **Mod Loader**: Minecraft Forge `47.2.0` 以上（`[47.0, 49)`） / Java 17
* **必須前提 Mod**:
  * **Apotheosis** (`7.4.8` 以上)
  * **Placebo** (`8.6.2` 以上 — Apotheosis の前提ライブラリ)
  * **Apothic Attributes / AttributesLib** (`1.3.5` 以上 — Apotheosis の前提ライブラリ)

### 導入方法

1. Minecraft `1.20.1` 用の Forge（推奨 `47.2.0` 以降）と上記の必須前提 Mod を導入します。
2. 本 Mod の `.jar` ファイルを `mods` フォルダに配置して起動してください。

### ライセンス・クレジット

本プロジェクトは**ソースコード**と**アートアセット**で異なるライセンス（分割ライセンス）を採用しています。詳細はリポジトリ内の [`LICENSE`](./LICENSE) をご確認ください。

* **ソースコード・データ定義**: **MIT License** (`Copyright (c) 2026 Mare`)
  * 本 Mod のコードの一部は [Shadows-of-Fire / Stormraven Studios, LLC による **Apotheosis**](https://github.com/Shadows-of-Fire/Apotheosis)（MIT License）の実装を基に Minecraft 1.20.1 向けに適合・バックポートしたものです。
* **アートアセット（テクスチャ・3Dモデル・アイコン等）**: **All Rights Reserved (ARR)** (`Copyright (c) 2026 Mare`)
  * 本 Mod に含まれるすべてのモデル・テクスチャ・アイコンは本 Mod 向けに新規制作された独自アセットです。権利者の書面による許可なく、アセット単体の抽出・改変・再配布・他 Mod やリソースパックへの転用を行うことは禁止されています。

---

## English

**Gem Case Backport** is an mod that backports the **Gem Case** storage and gem-upgrading workstation from **Apotheosis** (Minecraft 1.21.1) to **Minecraft 1.20.1 (Forge)**.

### Requirements & Dependencies

* **Minecraft**: `1.20.1`
* **Mod Loader**: Minecraft Forge `47.2.0`+ (`[47.0, 49)`) / Java 17
* **Required Mods**:
  * **Apotheosis** (`7.4.8`+)
  * **Placebo** (`8.6.2`+)
  * **Apothic Attributes / AttributesLib** (`1.3.5`+)

### Installation

1. Install Minecraft `1.20.1`, Forge (`47.2.0` or newer), and the required dependencies listed above.
2. Drop the `gemcasebackport-*.jar` file into your instance's `mods/` directory.

### License & Credits

This project uses a split license separating code from artistic assets. See [`LICENSE`](./LICENSE) for full legal terms.

* **Source Code & Data**: **MIT License** (`Copyright (c) 2026 Mare`)
  * Portions of the code are adapted and backported from [**Apotheosis** by Shadows_of_Fire / Stormraven Studios, LLC](https://github.com/Shadows-of-Fire/Apotheosis), which is licensed under the MIT License.
* **Artistic Assets (Models, Textures, Icons)**: **All Rights Reserved (ARR)** (`Copyright (c) 2026 Mare`)
  * All 3D models, block/GUI textures, and icons in this repository were created from scratch specifically for Gem Case Backport. Unauthorized copying, extraction, modification, or redistribution of these assets in other mods, resource packs, or standalone distributions is prohibited without prior written permission.
