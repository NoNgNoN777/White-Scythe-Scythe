# White Scythe Core — Plan v1.2.0 (`feat/3tier-models-and-review-fixes`)

> **Branch:** `feat/3tier-models-and-review-fixes` (แยกจาก `main` เพื่อให้เก็บเป็นแผน/พัฒนาและทดสอบได้อิสระโดยไม่กระทบโค้ดหลักบน `main` — ถ้าไม่เอาสามารถลบหรือพักบรานช์นี้ได้ทันทีโดยไม่ต้องรื้อ)

![White Scythe 3-Tier Awakening Concept](white_scythe_3tier_concept.png)

---

## Part A — แก้บั๊กจาก Code Review (Priority สูง — ควรรวมเข้า `main` แน่นอน)

### A1. เปิดระบบ Enchant ให้ครบทุกเล่ม
- **ปัญหา:** ใน Minecraft `1.21.1` การ `extends SwordItem` อย่างเดียวไม่สามารถลง Enchant (`Mending`, `Unbreaking`, `Sharpness`, `Looting`, `Fire Aspect`, `Sweeping Edge`) ได้หากไม่อยู่ใน Item Tags
- **แผนแก้:** เพิ่มไฟล์แท็กสำหรับเคียวทั้ง 3 ขั้น (`white_scythe_dormant`, `white_scythe_awakened`, `white_scythe`):
  - `data/minecraft/tags/item/swords.json`
  - `data/minecraft/tags/item/enchantable/durability.json`
  - `data/minecraft/tags/item/enchantable/vanishing.json`

### A2. แก้จังหวะ i-frames ทั้งสกิลและผลึก Stage 4–5
- **ปัญหา:**
  1. `CrescentSlashHandler.java`: กดคลิกขวาต่อจากการฟันปกติทันที ดาเมจ `10` โดน i-frames กลืนเป็น `0`
  2. `JudgmentCubeEntity.java`: ผลึก Stage 4–5 บิน `9–11 ticks` แล้วไปเริ่ม i-frames ใหม่ ทำให้การฟันปกติครั้งถัดไปของเรากลายเป็น `0` และไม่นับคอมโบ
- **แผนแก้:**
  - ใส่ `target.invulnerableTime = 0;` ก่อน `target.hurt(...)` ใน `CrescentSlashHandler`
  - รีเซ็ต `target.invulnerableTime = 0;` **หลัง** `target.hurt(...)` ใน `JudgmentCubeEntity.detonate()` เพื่อไม่ให้ผลึกกลืนการฟันครั้งถัดไปของผู้เล่น

### A3. กติกาเป้าหมายสกิล, กำแพง และ PvP ปิด
- **แผนแก้:**
  - เช็กผล `if (target.hurt(...))` ก่อนค่อยใส่ `Slowness` และ `target.push(...)` (แก้ปัญหาผู้เล่นที่ปิด PvP ไม่เสียเลือดแต่ยังโดนผลัก/โดนสโลว์)
  - กรองเป้าหมายไม่ให้สกิล AoE/คลื่นไปโดน `AbstractVillager`, สัตว์เลี้ยงที่มีเจ้าของ (`OwnableEntity` ที่มี owner), และ `ArmorStand`
  - ใน `CrescentSlashHandler` ใช้ `level.clip(..., ClipContext.Block.COLLIDER, ...)` ให้คลื่นหยุดเมื่อชนกำแพงทึบ (ไม่ทะลุกำแพง)

### A4. แก้ระบบคอมโบและคูลดาวน์
- **ฮิตแรกหลัง Stage 5 หาย:** ใน `WhiteScytheItem.inventoryTick()` แยกเคส `finisherReformReady` ให้รีเซ็ตเฉพาะ `SPENT_CUBES = 0` และ `REFORM_AT_TICK = 0L` (ไม่ล้าง `COMBO_HITS` ของรอบใหม่ที่ผู้เล่นเพิ่งฟันต่อภายใน 1.1 วิ)
- **กัน Better Combat กวาดหลายตัวนับคอมโบรัว:** จำกัดการนับคอมโบจากการฟันปกติสูงสุด `1 ฮิตต่อ 1 ทีฟัน` (`now == lastTick` guard สำหรับ melee hit)
- **กันถือเคียว 2 เล่มสลับข้ามคูลดาวน์:** ย้ายตัวเก็บคูลดาวน์ (`slash`, `judgment`, `parry`) ไปผูกกับ `Player` persistent data แล้ว sync ค่าล่าสุดลง `ItemStack` เพื่อให้ HUD แสดงผลตรงกันทุกเล่ม

### A5. จุดเล็กที่เก็บงานพ่วง
- เอา `Items.NETHER_STAR` ออกจาก `getRepairIngredient()` เหลือเฉพาะ `Items.AMETHYST_SHARD` และ `Items.QUARTZ` (กันคนเผลอใช้ของแพงซ่อม)
- ดึงตัวเลขดาเมจ Passive ใน Tooltip จาก `WhiteScytheConfig.getOrDefault(...)` แทนเลขตายตัว
- ลบคำว่า `"Design #7"` ออกจาก Tooltip ที่ผู้เล่นเห็นในเกม
- บันทึก/โหลด `fallbackTargetPos` (X, Y, Z) ลง NBT ใน `JudgmentCubeEntity` (กันบั๊กโหลดเซฟระหว่างผลึกบินแล้วบินไป `0,0,0`)

---

## Part B — โมเดล GeckoLib แยกหน้าตาครบทั้ง 3 ขั้น (3-Tier Distinct Visuals)

| ขั้น | Item ID | โมเดล & เท็กซ์เจอร์ | ความสามารถ |
| :--- | :--- | :--- | :--- |
| **Tier 1: Dormant** | `white_scythe:white_scythe_dormant` | `white_scythe_dormant.geo.json` + `white_scythe_dormant.png` (**ไม่มี Glowmask**) — เคียวเหล็กน้ำแข็งเต็มใบมีสันเหล็กทึบเชื่อมก้อนผลึกที่ถูกผนึก 4 ก้อนกับปลายเคียว | DMG `7.0` / Dur `800` · Passive 2 ขั้น (`+6/+9`) · Parry ลดดาเมจ 60% (`+1` ฮิต) |
| **Tier 2: Awakened** | `white_scythe:white_scythe_awakened` | `white_scythe_07.geo.json` + `white_scythe_07.png` + `white_scythe_07_glowmask.png` (**โมเดล Design #7 ปัจจุบัน**) — สันเหล็กแตกออกปลดปล่อย 5 ก้อนผลึกลอยหมุน + แฉก + ละออง | DMG `9.5` / Dur `1800` · **ปลดล็อกสกิลทั้งหมดตามวิดีโอเทรลเลอร์ครบชุด!** (Passive 5 ขั้น `+8..+24` + Overcharge + เสาผลึก 6 ต้น · Parry 100% + `+3` ฮิต + Counter Shockwave · `White Crescent Slash` · `Air-Forged Judgment` + `Recall Burst` + เสาผลึก 8 ต้น · Co-op Safe) |
| **Tier 3: Transcendent** | `white_scythe:white_scythe` | `white_scythe_transcendent.geo.json` + `white_scythe_transcendent.png` + `white_scythe_transcendent_glowmask.png` — เพิ่ม 4 กลุ่มกระดูกอนิเมชัน + ปลอกด้ามขลิบทองอ่อน + Bloom เต็มระดับ | DMG `12.0` / Dur `3000` (กันไฟ) · ใช้ชุดสกิล Tier 2 ได้ครบ + **สกิล/เมคานิคเฉพาะของ Tier 3 (TBD — รอออกแบบเพิ่มเติม)** |

### ชิ้นส่วนที่เพิ่มใน Tier 3 (`white_scythe_transcendent.geo.json`)
1. `transcendent_halo` — วงแหวนผลึกสีฟ้าเรืองแสง 6 ชิ้น ลอยหมุนโคจรรอบไหล่เคียว
2. `transcendent_wing_arc` — แนวปีกใบมีดผลึกเรียวแหลม 5 ชิ้น ลอยโค้งเหนือสันเคียว
3. `transcendent_core` — แกนผลึกสีฟ้าสว่างลอยหมุนอยู่ด้านในวงโค้งเคียว
4. `transcendent_fins` — ปลายเคียวคมยาวขึ้นและแฉกพลังงานด้านหลัง

### งานเทคนิคฝั่ง Client / Asset
- อัปเดต `WhiteScytheModel` และ `WhiteScytheRenderer` ให้เลือก `.geo.json`, `.png`, และเปิด/ปิด `AutoGlowingGeoLayer` ตาม `ScytheTier`
- อัปเดต `tools/convert_model.ps1` ให้รับ path แบบ relative (ไม่ฮาร์ดโค้ด path เครื่องเดียว) และสร้าง `.bbmodel` พรีวิวแยกครบทั้ง 3 ขั้นใน `models/`

---

## Part C — Backlog / ไอเดียเก็บไว้พิจารณาทีหลัง (ยังไม่เร่ง)
- แยกตัวเลือก `ambientParticlesEnabled` ไปอยู่ **Client Config** (`whitescythe-client.toml`) เพื่อให้ผู้เล่นแต่ละคนเปิด/ปิดละอองแสงเองได้โดยไม่ต้องแก้ฝั่งเซิร์ฟเวอร์
- เพิ่ม GitHub Actions CI (`.github/workflows/build.yml`) ให้รัน `./gradlew build` อัตโนมัติทุกครั้งที่ push
- สูตรคราฟต์ / วิธีได้เคียว **Tier 1 (Dormant)** และหินปลุกพลัง 2 ชิ้น (`awakening_crystal`, `transcendent_core`) — เว้นไว้กำหนดใน **FTB Quests / KubeJS** ตอนทำแพ็ก L4

---

## สถานะการดำเนินงาน
- [x] แยกบรานช์ `feat/3tier-models-and-review-fixes` จาก `main`
- [x] จัดทำภาพคอนเซ็ปต์ 3 ขั้นและเอกสารแผนงาน (`docs/PLAN_V1_2_0.md`)
- [ ] ลงมือแก้ **Part A** (บั๊กรีวิวทั้งหมด)
- [ ] ลงมือทำ **Part B** (โมเดล GeckoLib แยก 3 ขั้น)
- [ ] บิลด์ `./gradlew build` + ตรวจ JAR/JSON และเทสในเกมจริงก่อน merge เข้า `main`
