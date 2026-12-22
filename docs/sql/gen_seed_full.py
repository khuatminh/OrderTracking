"""Sinh seed-full.sql: dữ liệu demo nhiều, nhất quán cho mọi bảng của shop_db.
Chạy: python3 -I gen_seed.py <đường dẫn file output>
Kết quả cố định (random.seed) nên chạy lại cho cùng ID; SQL dùng ON DUPLICATE KEY UPDATE id = id.
"""
import hashlib
import random
import sys
from decimal import Decimal, ROUND_HALF_UP

random.seed(20261113)
OUT = sys.argv[1]
PASSWORD_HASH = "$2a$10$t9z.uWpjBjixqHIkQIalx.Lo84TUfkzZbviTf31mmCVgnhWYqhely"  # Demo123!
SHIPPING_FEE = 30_000

KIND = {"user": 1, "category": 2, "product": 3, "variant": 4, "image": 5, "inventory": 6, "cart": 7,
        "cart_item": 8, "coupon": 9, "user_coupon": 10, "order": 11, "order_item": 12, "payment": 13,
        "carrier": 14, "shipment": 15, "tracking": 16, "reset": 17, "user_role": 18}
counters = {k: 0 for k in KIND}


def new_id(kind):
    counters[kind] += 1
    return f"a{KIND[kind]:07d}-0000-4000-8000-{counters[kind]:012d}"


def q(v):
    if v is None:
        return "NULL"
    if isinstance(v, bool):
        return "1" if v else "0"
    if isinstance(v, (int,)):
        return str(v)
    if isinstance(v, Raw):
        return v.sql
    return "'" + str(v).replace("\\", "\\\\").replace("'", "''") + "'"


class Raw:
    def __init__(self, sql):
        self.sql = sql


def ago(minutes):
    """Thời điểm cách hiện tại `minutes` phút (âm = tương lai)."""
    return Raw(f"TIMESTAMPADD(MINUTE, {-int(minutes)}, NOW())")


tables = {}


def add(table, row):
    tables.setdefault(table, []).append(row)


# ---------------------------------------------------------------- users
FIRST = ["An", "Bình", "Chi", "Dũng", "Giang", "Hà", "Hải", "Hạnh", "Hoa", "Hùng", "Hương", "Khánh", "Lan", "Linh",
         "Long", "Mai", "Minh", "Nam", "Ngọc", "Nhung", "Phong", "Phương", "Quân", "Quỳnh", "Sơn", "Tâm", "Thảo",
         "Thắng", "Trang", "Trung", "Tú", "Tuấn", "Uyên", "Việt", "Vy", "Yến", "Đức", "Hiếu", "Kiên", "Thu"]
LAST = ["Nguyễn", "Trần", "Lê", "Phạm", "Hoàng", "Huỳnh", "Phan", "Vũ", "Võ", "Đặng", "Bùi", "Đỗ", "Hồ", "Ngô"]
MIDDLE = ["Văn", "Thị", "Minh", "Đức", "Thu", "Ngọc", "Quốc", "Thanh", "Hoàng", "Gia"]
ADDRESSES = [
    "12 Nguyễn Trãi, Thanh Xuân, Hà Nội", "88 Láng Hạ, Đống Đa, Hà Nội", "242 Cầu Giấy, Cầu Giấy, Hà Nội",
    "5 Hàng Bài, Hoàn Kiếm, Hà Nội", "101 Trần Duy Hưng, Cầu Giấy, Hà Nội", "34 Kim Mã, Ba Đình, Hà Nội",
    "254 Nguyễn Văn Linh, Quận 7, TP. Hồ Chí Minh", "19 Lê Lợi, Quận 1, TP. Hồ Chí Minh",
    "77 Phan Xích Long, Phú Nhuận, TP. Hồ Chí Minh", "150 Cách Mạng Tháng 8, Quận 3, TP. Hồ Chí Minh",
    "45 Võ Văn Ngân, TP. Thủ Đức, TP. Hồ Chí Minh", "9 Bạch Đằng, Hải Châu, Đà Nẵng",
    "61 Nguyễn Văn Linh, Thanh Khê, Đà Nẵng", "23 Lạch Tray, Ngô Quyền, Hải Phòng", "8 Hùng Vương, Ninh Kiều, Cần Thơ",
    "17 Trần Phú, Nha Trang, Khánh Hòa", "40 Lê Duẩn, TP. Huế, Thừa Thiên Huế", "66 Hai Bà Trưng, TP. Vinh, Nghệ An",
]

users = []  # dict: id, username, name, phone, address, role, deleted


def make_user(username, name, phone, role, created_ago, deleted=False, gender=None):
    uid = new_id("user")
    u = {"id": uid, "username": username, "name": name, "phone": phone, "role": role,
         "address": random.choice(ADDRESSES), "deleted": deleted}
    users.append(u)
    add("users", {
        "id": uid, "username": username, "password_hash": PASSWORD_HASH, "name": name,
        "email": f"{username}@example.com", "phone": phone, "address": u["address"],
        "dob": f"{random.randint(1975, 2004)}-{random.randint(1, 12):02d}-{random.randint(1, 28):02d}",
        "gender": gender or random.choice(["MALE", "FEMALE"]),
        "avatar_url": f"https://i.pravatar.cc/150?u={username}",
        "created_at": ago(created_ago), "created_by": "seed", "updated_at": ago(created_ago),
        "updated_by": "seed", "deleted": deleted})
    return u


def vn_name(i):
    return f"{LAST[i % len(LAST)]} {MIDDLE[(i * 3) % len(MIDDLE)]} {FIRST[(i * 7) % len(FIRST)]}"


admins = [make_user(f"admin0{i}", f"Quản trị viên {i}", f"09810000{i:02d}", "ADMIN", 200 * 1440) for i in (1, 2)]
shippers = [make_user(f"shipper0{i}", vn_name(100 + i), f"09820000{i:02d}", "SHIPPER", 190 * 1440, gender="MALE")
            for i in range(1, 7)]
customers = [make_user(f"khach{i:02d}", vn_name(i), f"09830{i:05d}", "USER",
                       random.randint(60, 180) * 1440, deleted=(i >= 39)) for i in range(1, 41)]
active_customers = [c for c in customers if not c["deleted"]]

# ---------------------------------------------------------------- catalog
CATALOG = [
    ("PHONE", "Điện thoại & Máy tính bảng", "Điện thoại thông minh, máy tính bảng chính hãng", [
        ("Điện thoại Nova X5", 7_990_000, "phone"), ("Điện thoại Nova X5 Pro", 11_490_000, "phone"),
        ("Điện thoại Lumo A3", 3_290_000, "phone"), ("Điện thoại Lumo A3 Lite", 2_490_000, "phone"),
        ("Máy tính bảng Tabby 11", 8_990_000, "phone"), ("Máy tính bảng Tabby Mini", 5_490_000, "phone")]),
    ("LAPTOP", "Laptop & Máy tính", "Laptop văn phòng, gaming và linh kiện", [
        ("Laptop AeroBook 14", 18_990_000, "laptop"), ("Laptop AeroBook 16 Pro", 32_490_000, "laptop"),
        ("Laptop Gaming Raptor 15", 27_990_000, "laptop"), ("Màn hình ViewMax 27 inch 2K", 5_890_000, "single"),
        ("Bàn phím cơ KeyLite 87", 1_290_000, "color"), ("Chuột không dây SilentM", 390_000, "color")]),
    ("AUDIO", "Âm thanh", "Tai nghe, loa bluetooth", [
        ("Tai nghe không dây Buds Air", 1_490_000, "color"), ("Tai nghe chụp tai Studio H7", 2_890_000, "color"),
        ("Loa bluetooth Boom Mini", 790_000, "color"), ("Loa bluetooth Boom Max", 2_190_000, "color"),
        ("Tai nghe thể thao RunFit", 690_000, "color"), ("Micro thu âm PodCast One", 1_690_000, "single")]),
    ("HOME", "Đồ gia dụng", "Thiết bị nhà bếp và gia đình", [
        ("Nồi chiên không dầu Crispy 5L", 1_890_000, "single"), ("Máy xay sinh tố PowerBlend", 990_000, "color"),
        ("Bình đun siêu tốc 1.7L", 390_000, "color"), ("Máy lọc không khí PureAir 30", 3_490_000, "single"),
        ("Robot hút bụi CleanBot S2", 6_990_000, "single"), ("Bộ nồi inox 5 món", 1_290_000, "single")]),
    ("BOOK", "Sách", "Sách kỹ năng, văn học, lập trình", [
        ("Sách: Lập trình Java cơ bản", 189_000, "single"), ("Sách: Spring Boot thực chiến", 259_000, "single"),
        ("Sách: Thiết kế cơ sở dữ liệu", 219_000, "single"), ("Sách: Kỹ năng giao tiếp", 99_000, "single"),
        ("Sách: Tư duy nhanh và chậm", 179_000, "single"), ("Sách: Nhà giả kim", 89_000, "single")]),
    ("FASHION", "Thời trang nam nữ", "Áo, quần, phụ kiện thời trang", [
        ("Áo thun cotton Basic", 199_000, "clothes"), ("Áo sơ mi Oxford", 349_000, "clothes"),
        ("Quần jean slim fit", 499_000, "clothes"), ("Áo khoác gió 2 lớp", 599_000, "clothes"),
        ("Váy midi hoa nhí", 459_000, "clothes"), ("Áo polo thể thao", 279_000, "clothes")]),
    ("SHOES", "Giày & Dép", "Giày thể thao, sandal, dép", [
        ("Giày chạy bộ Sprint 2", 1_290_000, "shoes"), ("Giày sneaker Classic Low", 890_000, "shoes"),
        ("Sandal quai ngang Comfy", 290_000, "shoes"), ("Giày da công sở Derby", 1_490_000, "shoes"),
        ("Dép đi trong nhà Cloud", 149_000, "shoes"), ("Giày leo núi TrailPro", 1_890_000, "shoes")]),
    ("BEAUTY", "Làm đẹp & Sức khỏe", "Mỹ phẩm, chăm sóc cá nhân", [
        ("Sữa rửa mặt dịu nhẹ 150ml", 159_000, "single"), ("Kem chống nắng SPF50 50ml", 289_000, "single"),
        ("Serum Vitamin C 30ml", 399_000, "single"), ("Máy sấy tóc ion 1800W", 690_000, "color"),
        ("Bàn chải điện SonicCare", 890_000, "color"), ("Cân sức khỏe điện tử", 349_000, "single")]),
]

VARIANT_SHAPES = {
    "phone": lambda: [(c, s, d) for c in ["Đen", "Xanh", "Bạc"][:random.randint(2, 3)]
                      for s, d in [("128GB", 0), ("256GB", 2_000_000)]],
    "laptop": lambda: [("Xám", s, d) for s, d in [("16GB/512GB", 0), ("32GB/1TB", 6_000_000)]],
    "color": lambda: [(c, None, 0) for c in random.sample(["Đen", "Trắng", "Xanh", "Hồng", "Xám"], random.randint(2, 3))],
    "clothes": lambda: [(c, s, 0) for c in random.sample(["Trắng", "Đen", "Xanh navy", "Be"], 2)
                        for s in ["S", "M", "L", "XL"]],
    "shoes": lambda: [(c, s, 0) for c in random.sample(["Trắng", "Đen", "Xám"], random.randint(1, 2))
                      for s in ["39", "40", "41", "42", "43"]],
    "single": lambda: [(None, None, 0)],
}

variants = []  # dict: id, sku, price, product_name, active
product_rows = []
DELETED_PRODUCTS = {("FASHION", 4), ("AUDIO", 5)}  # vài sản phẩm ngừng bán (xóa mềm)

for cat_code, cat_name, cat_desc, items in CATALOG:
    cid = new_id("category")
    add("categories", {"id": cid, "name": cat_name, "description": cat_desc, "created_at": ago(220 * 1440),
                       "created_by": "seed", "updated_at": ago(220 * 1440), "updated_by": "seed", "deleted": False})
    for pidx, (pname, base, shape) in enumerate(items):
        pid = new_id("product")
        deleted = (cat_code, pidx) in DELETED_PRODUCTS
        created = random.randint(150, 210) * 1440
        sku_root = f"SD-{cat_code}-{pidx + 1:02d}"
        add("products", {
            "id": pid, "name": pname,
            "description": f"{pname} - hàng chính hãng, bảo hành theo chính sách cửa hàng. Dữ liệu demo.",
            "category_id": cid, "product_thumb": f"https://picsum.photos/seed/{sku_root}/600/600",
            "created_at": ago(created), "created_by": "seed", "updated_at": ago(created), "updated_by": "seed",
            "deleted": deleted, "version": 0})
        for i in range(random.randint(1, 3)):
            add("product_images", {"id": new_id("image"), "product_id": pid,
                                   "img_url": f"https://picsum.photos/seed/{sku_root}-{i + 1}/800/800",
                                   "created_at": ago(created), "created_by": "seed", "updated_at": ago(created),
                                   "updated_by": "seed", "deleted": False})
        for vidx, (color, size, delta) in enumerate(VARIANT_SHAPES[shape]()):
            vid = new_id("variant")
            parts = [p for p in (color, size) if p]
            vname = " / ".join(parts) if parts else "Mặc định"
            sku = f"{sku_root}-{vidx + 1:02d}"
            price = base + delta
            v_deleted = deleted or (random.random() < 0.03)
            variants.append({"id": vid, "sku": sku, "price": price, "active": not v_deleted, "name": pname})
            add("product_variants", {
                "id": vid, "name": vname[:100], "product_id": pid, "sku": sku, "price": price, "color": color,
                "size": size, "created_at": ago(created), "created_by": "seed", "updated_at": ago(created),
                "updated_by": "seed", "deleted": v_deleted})
            r = random.random()
            stock = 0 if r < 0.12 else random.randint(1, 5) if r < 0.27 else random.randint(6, 10) if r < 0.42 \
                else random.randint(11, 200)
            rows = [stock]
            if random.random() < 0.1 and stock > 4:  # một biến thể nằm ở 2 kho
                rows = [stock // 2, stock - stock // 2]
            for qty in rows:
                add("inventory", {"id": new_id("inventory"), "product_variant_id": vid, "quantity_in_stock": qty,
                                  "created_at": ago(created), "created_by": "seed", "updated_at": ago(random.randint(0, 10) * 1440),
                                  "updated_by": "seed", "deleted": False})

active_variants = [v for v in variants if v["active"]]

# ---------------------------------------------------------------- carriers
CARRIERS = [("Giao Hàng Nhanh", "GHN", "1900636677", True), ("Giao Hàng Tiết Kiệm", "GHTK", "1900636886", True),
            ("Viettel Post", "VTP", "1900866868", True), ("J&T Express", "JNT", "1900108899", True),
            ("Ninja Van", "NJV", "1900886877", True), ("Vietnam Post", "VNP", "1900545481", False)]
carriers = []
for name, code, phone, active in CARRIERS:
    cid = new_id("carrier")
    carriers.append({"id": cid, "active": active})
    add("carriers", {"id": cid, "name": name, "code": f"SD_{code}", "phone_number": phone, "is_active": active,
                     "created_at": ago(230 * 1440), "created_by": "seed", "updated_at": ago(230 * 1440),
                     "updated_by": "seed", "deleted": False})
active_carriers = [c for c in carriers if c["active"]]

# ---------------------------------------------------------------- coupons
COUPONS = [  # code, name, type, value, min, max, limit, start_days_ago, expire_days_ago(None=không hạn), active
    ("WELCOME50K", "Giảm 50.000đ cho đơn đầu tiên", "FIXED", 50_000, 300_000, None, 1000, 180, None, True),
    ("SALE10", "Giảm 10% tối đa 200.000đ", "PERCENT", 10, 500_000, 200_000, 500, 150, None, True),
    ("FREESHIP30", "Giảm 30.000đ phí vận chuyển", "FIXED", 30_000, 0, None, 2000, 160, None, True),
    ("TECH15", "Giảm 15% đồ công nghệ, tối đa 1.000.000đ", "PERCENT", 15, 5_000_000, 1_000_000, 200, 90, None, True),
    ("FLASH100K", "Flash sale giảm 100.000đ", "FIXED", 100_000, 1_000_000, None, 300, 60, 30, True),
    ("SUMMER20", "Hè rực rỡ giảm 20%", "PERCENT", 20, 800_000, 300_000, 400, 170, 100, True),
    ("VIP500K", "Ưu đãi VIP giảm 500.000đ", "FIXED", 500_000, 10_000_000, None, 50, 120, None, True),
    ("BOOK25", "Giảm 25% sách, tối đa 80.000đ", "PERCENT", 25, 150_000, 80_000, 300, 100, None, True),
    ("OLD2025", "Mã cũ đã ngừng", "FIXED", 70_000, 400_000, None, 100, 400, 200, False),
    ("NEWYEAR", "Mã Tết sắp diễn ra", "PERCENT", 12, 600_000, 250_000, 500, -30, -60, True),
]
coupons = []
for code, name, typ, val, mn, mx, limit, start, expire, active in COUPONS:
    cid = new_id("coupon")
    coupons.append({"id": cid, "type": typ, "value": val, "min": mn, "max": mx, "start": start, "expire": expire,
                    "active": active})
    add("coupons", {"id": cid, "code": code, "name": name, "discount_type": typ, "discount_value": val,
                    "min_order_amount": mn, "max_discount_amount": mx, "usage_limit": limit,
                    "starts_at": ago(start * 1440), "expires_at": None if expire is None else ago(expire * 1440),
                    "is_active": active, "created_at": ago(max(start, 0) * 1440 + 1440), "created_by": "seed",
                    "updated_at": ago(max(start, 0) * 1440 + 1440), "updated_by": "seed", "deleted": False})


def coupon_discount(c, subtotal):
    if c["type"] == "PERCENT":
        d = int((Decimal(subtotal) * c["value"] / 100).quantize(Decimal(1), ROUND_HALF_UP))
        return min(d, c["max"]) if c["max"] else d
    return min(c["value"], subtotal)


def usable_coupons(order_days_ago, subtotal):
    return [c for c in coupons if c["active"] and c["start"] >= order_days_ago
            and (c["expire"] is None or c["expire"] <= order_days_ago) and subtotal >= c["min"]]


# ---------------------------------------------------------------- orders
LOCATIONS_HN = ["Kho tổng Hà Nội (Long Biên)", "Trung tâm phân loại Hà Nội", "Bưu cục Cầu Giấy", "Bưu cục Thanh Xuân"]
LOCATIONS_SG = ["Kho tổng TP. Hồ Chí Minh (Quận 12)", "Trung tâm phân loại Tân Bình", "Bưu cục Quận 7", "Bưu cục Thủ Đức"]
HUBS = ["Trung tâm trung chuyển Đà Nẵng", "Trung tâm trung chuyển Vinh", "Trung tâm trung chuyển Nha Trang"]
FAIL_REASONS = ["Không liên hệ được người nhận", "Khách hẹn giao lại ngày khác", "Sai địa chỉ, đang xác minh lại",
                "Khách không có nhà, đã để lại giấy báo"]


def pick_status(days):
    r = random.random()
    if days < 1:
        return "PENDING" if r < .6 else "CONFIRMED" if r < .85 else "CANCELLED" if r < .95 else "REJECTED"
    if days < 3:
        return "PENDING" if r < .12 else "CONFIRMED" if r < .35 else "SHIPPING" if r < .85 else \
            "CANCELLED" if r < .95 else "REJECTED"
    if days < 7:
        return "CONFIRMED" if r < .05 else "SHIPPING" if r < .4 else "DELIVERED" if r < .9 else \
            "CANCELLED" if r < .95 else "REJECTED"
    return "DELIVERED" if r < .82 else "CANCELLED" if r < .92 else "REJECTED"


shipper_pool = shippers + [{"id": None, "username": "shipper_demo"}]  # shipper_demo tra id bằng subquery


def shipper_ref(s):
    return Raw("(SELECT u.id FROM users u WHERE u.username = 'shipper_demo')") if s["id"] is None else s["id"]


def add_tracking(sid, status, location, note, at_ago, actor):
    add("tracking_logs", {"id": new_id("tracking"), "shipment_id": sid, "status": status, "location": location,
                          "note": note, "occurred_at": ago(at_ago), "created_at": ago(at_ago), "created_by": actor,
                          "updated_at": ago(at_ago), "updated_by": actor, "deleted": False})


def add_shipment(order, created_ago, final_status, final_ago=None):
    """Tạo shipment + chuỗi tracking log; final_status: PICKED_UP/IN_TRANSIT/AT_SORT_FACILITY/DELIVERED/FAILED."""
    sid = new_id("shipment")
    shipper = random.choice(shipper_pool)
    carrier = random.choice(active_carriers)
    south = "Hồ Chí Minh" in order["address"] or "Cần Thơ" in order["address"]
    locs = LOCATIONS_SG if south else LOCATIONS_HN
    actor = shipper["username"]
    events = [("PICKED_UP", locs[0], "Shipper đã lấy hàng", created_ago)]
    t = created_ago
    if final_status != "PICKED_UP":
        t = max(t - random.randint(240, 900), 5)
        events.append(("IN_TRANSIT", random.choice(HUBS), "Kiện hàng đang được vận chuyển", t))
    if final_status in ("AT_SORT_FACILITY", "DELIVERED", "FAILED"):
        t = max(t - random.randint(180, 600), 4)
        events.append(("AT_SORT_FACILITY", locs[1], "Đã quét mã kiện hàng tại trung tâm phân loại", t))
    delivered_at = None
    if final_status in ("DELIVERED", "FAILED"):
        end = final_ago if final_ago is not None else max(t - random.randint(120, 900), 2)
        end = min(end, t - 1) if t > 2 else 1
        end = max(end, 1)
        if final_status == "DELIVERED":
            events.append(("DELIVERED", order["address"], "Đã giao, có ảnh đồng kiểm và chữ ký người nhận", end))
            delivered_at = end
        else:
            events.append(("FAILED", random.choice(locs[2:]), random.choice(FAIL_REASONS), end))
        t = end
    for status, loc, note, at in events:
        add_tracking(sid, status, loc, note, at, actor)
    add("shipments", {
        "id": sid, "order_id": order["id"], "carrier_id": carrier["id"], "status": final_status,
        "tracking_number": f"SD{counters['shipment']:07d}", "shipped_at": ago(created_ago),
        "delivered_at": None if delivered_at is None else ago(delivered_at),
        "estimated_delivery_at": ago(created_ago - 3 * 1440), "shipper_id": shipper_ref(shipper),
        "proof_photo_url": f"/uploads/shipments/{sid}/photo-demo.jpg" if delivered_at else None,
        "signature_url": f"/uploads/shipments/{sid}/signature-demo.png" if delivered_at else None,
        "created_at": ago(created_ago), "created_by": actor, "updated_at": ago(t), "updated_by": actor,
        "deleted": False})
    return t


used_coupon_by_user = []
N_ORDERS = 320
for n in range(N_ORDERS):
    r = random.random()
    days = random.uniform(0, 1) if r < .06 else random.uniform(1, 7) if r < .25 else \
        random.uniform(7, 60) if r < .75 else random.uniform(60, 150)
    order_ago = int(days * 1440) + random.randint(5, 50)
    customer = random.choice(active_customers)
    status = pick_status(days)
    oid = new_id("order")
    chosen = random.sample(active_variants, random.choices([1, 2, 3, 4], [45, 30, 17, 8])[0])
    lines = [(v, random.choices([1, 2, 3], [70, 22, 8])[0]) for v in chosen]
    subtotal = sum(v["price"] * qty for v, qty in lines)
    coupon = None
    options = usable_coupons(days, subtotal)
    if options and random.random() < 0.25:
        coupon = random.choice(options)
        discount = coupon_discount(coupon, subtotal)
        used_coupon_by_user.append((customer, coupon, order_ago))
    else:
        discount = int((Decimal(subtotal) * Decimal("0.05")).quantize(Decimal(1), ROUND_HALF_UP))
    total = subtotal - discount + SHIPPING_FEE
    if random.random() < 0.12:
        recipient, phone, address = vn_name(500 + n), f"0912{n:06d}", random.choice(ADDRESSES)
    else:
        recipient, phone, address = customer["name"], customer["phone"], customer["address"]
    order = {"id": oid, "address": address}

    last_change = order_ago  # phút trước: lần đổi trạng thái gần nhất
    failed_delivery = False
    if status == "SHIPPING":
        pickup = max(order_ago - random.randint(120, 900), 30)
        age_h = pickup / 60
        st = "PICKED_UP" if age_h < 10 else random.choice(["IN_TRANSIT", "AT_SORT_FACILITY"])
        last_change = add_shipment(order, pickup, st)
    elif status == "DELIVERED":
        pickup = max(order_ago - random.randint(180, 1200), 60)
        last_change = add_shipment(order, pickup, "DELIVERED")
    elif status == "CONFIRMED":
        last_change = max(order_ago - random.randint(10, 300), 1)
    elif status == "CANCELLED" and days > 1 and random.random() < 0.4:
        # Mỗi đơn chỉ giao một lần: giao thất bại thì đơn bị hủy.
        pickup = max(order_ago - random.randint(120, 600), 60)
        last_change = add_shipment(order, pickup, "FAILED")
        failed_delivery = True
    elif status in ("CANCELLED", "REJECTED"):
        last_change = max(order_ago - random.randint(10, 600), 1)

    add("orders", {
        "id": oid, "user_id": customer["id"], "coupon_id": coupon["id"] if coupon else None,
        "subtotal_amount": subtotal, "discount_amount": discount, "shipping_fee": SHIPPING_FEE,
        "total_amount": total, "status": status, "recipient_name": recipient, "recipient_phone": phone,
        "shipping_address": address, "created_at": ago(order_ago), "created_by": customer["username"],
        "updated_at": ago(last_change), "updated_by": customer["username"] if status in ("PENDING", "CANCELLED") and not failed_delivery
        else "admin01", "deleted": False})
    for v, qty in lines:
        add("order_items", {"id": new_id("order_item"), "order_id": oid, "product_variant_id": v["id"],
                            "quantity": qty, "unit_price": v["price"], "created_at": ago(order_ago),
                            "created_by": customer["username"], "updated_at": ago(order_ago),
                            "updated_by": customer["username"], "deleted": False})

    method = random.choices(["COD", "BANK_TRANSFER", "E_WALLET"], [50, 30, 20])[0]
    online = method != "COD"
    paid_at = None
    if status == "DELIVERED":
        pay_status, paid_at = "PAID", (order_ago - 2 if online else last_change)
    elif status in ("PENDING", "CONFIRMED", "SHIPPING"):
        if online and random.random() < 0.85:
            pay_status, paid_at = "PAID", order_ago - 2
        else:
            pay_status = "PENDING"
    elif status == "REJECTED":
        pay_status = "REFUND_PENDING" if online else "CANCELLED"
        paid_at = order_ago - 2 if online else None
    else:  # CANCELLED
        pay_status = "REFUNDED" if online else "CANCELLED"
        paid_at = order_ago - 2 if online else None
    add("payments", {"id": new_id("payment"), "order_id": oid, "payment_method": method, "amount": total,
                     "status": pay_status, "transaction_id": f"TXN{counters['payment']:08d}" if online else None,
                     "paid_at": None if paid_at is None else ago(max(paid_at, 1)), "created_at": ago(order_ago),
                     "created_by": customer["username"], "updated_at": ago(last_change),
                     "updated_by": customer["username"], "deleted": False})

# ---------------------------------------------------------------- user_coupons
given = set()
for customer, coupon, at in used_coupon_by_user:
    key = (customer["id"], coupon["id"])
    if key in given:
        continue
    given.add(key)
    add("user_coupons", {"id": new_id("user_coupon"), "user_id": customer["id"], "coupon_id": coupon["id"],
                         "used": 1, "created_at": ago(at + 1440), "created_by": "seed", "updated_at": ago(at),
                         "updated_by": customer["username"], "deleted": False})
for customer in active_customers:
    for coupon in random.sample(coupons, random.randint(1, 3)):
        key = (customer["id"], coupon["id"])
        if key in given:
            continue
        given.add(key)
        add("user_coupons", {"id": new_id("user_coupon"), "user_id": customer["id"], "coupon_id": coupon["id"],
                             "used": 0, "created_at": ago(random.randint(1, 60) * 1440), "created_by": "seed",
                             "updated_at": ago(1440), "updated_by": "seed", "deleted": False})

# ---------------------------------------------------------------- carts
deleted_variants = [v for v in variants if not v["active"]]
for customer in active_customers[:32]:
    cart_id = new_id("cart")
    created = random.randint(1, 50) * 1440
    add("carts", {"id": cart_id, "user_id": customer["id"], "created_at": ago(created),
                  "created_by": customer["username"], "updated_at": ago(random.randint(0, 1440)),
                  "updated_by": customer["username"], "deleted": False})
    picks = random.sample(active_variants, random.randint(0, 5))
    if deleted_variants and random.random() < 0.15:
        picks.append(random.choice(deleted_variants))  # món đã ngừng bán: hiện UNAVAILABLE
    for v in picks:
        add("cart_items", {"id": new_id("cart_item"), "cart_id": cart_id, "product_variant_id": v["id"],
                           "quantity": random.choices([1, 2, 3, 15], [60, 25, 10, 5])[0],
                           "created_at": ago(created), "created_by": customer["username"],
                           "updated_at": ago(random.randint(0, created)), "updated_by": customer["username"],
                           "deleted": random.random() < 0.1})

# ---------------------------------------------------------------- password reset tokens
DEMO_RESET_TOKEN = "demo-reset-khach01"
for i, customer in enumerate(active_customers[:6]):
    raw = DEMO_RESET_TOKEN if i == 0 else f"seed-token-{customer['username']}"
    if i == 0:
        expires, used = ago(-1440), None             # còn hạn 1 ngày, chưa dùng → dùng thử được
    elif i % 2:
        expires, used = ago(30 * 1440), ago(30 * 1440 + 5)   # đã dùng
    else:
        expires, used = ago(10 * 1440), None          # đã hết hạn
    add("password_reset_tokens", {
        "id": new_id("reset"), "user_id": customer["id"], "token_hash": hashlib.sha256(raw.encode()).hexdigest(),
        "expires_at": expires, "used_at": used, "deleted": False, "created_at": ago(30 * 1440 + 15),
        "created_by": customer["username"], "updated_at": ago(1440), "updated_by": customer["username"]})

# ---------------------------------------------------------------- write SQL
ORDER = ["users", "categories", "products", "product_images", "product_variants", "inventory", "carriers",
         "coupons", "user_coupons", "carts", "cart_items", "orders", "order_items", "payments", "shipments",
         "tracking_logs", "password_reset_tokens"]

out = []
out.append("""-- Seed dữ liệu demo lớn cho TẤT CẢ các bảng của shop_db. Sinh bằng: python3 docs/sql/gen_seed_full.py seed-full.sql (đừng sửa tay).
-- Chạy SAU: seed.sql, migration-shipper.sql, migration-auth.sql.
-- Mọi tài khoản trong file này có mật khẩu: Demo123!
--   admin01, admin02            (ADMIN)
--   shipper01 .. shipper06      (SHIPPER)
--   khach01 .. khach38          (USER; khach39, khach40 đã xóa mềm)
-- ID bắt đầu bằng 'a00000..', SKU 'SD-...', carrier code 'SD_...'. Thời gian tính tương đối theo NOW().
-- Chạy lại an toàn: bản ghi trùng id/khóa unique được giữ nguyên (ON DUPLICATE KEY UPDATE id = id).
USE shop_db;
SET NAMES utf8mb4;
START TRANSACTION;
""")
for table in ORDER:
    rows = tables.get(table, [])
    if not rows:
        continue
    cols = list(rows[0].keys())
    out.append(f"\n-- {table}: {len(rows)} dòng")
    for start in range(0, len(rows), 200):
        chunk = rows[start:start + 200]
        values = ",\n".join("(" + ", ".join(q(r[c]) for c in cols) + ")" for r in chunk)
        out.append(f"INSERT INTO {table} ({', '.join(cols)}) VALUES\n{values}\nON DUPLICATE KEY UPDATE id = id;")

out.append("""
-- user_roles: gán role theo username
INSERT INTO user_roles (id, user_id, role_id, created_at, created_by, deleted)
SELECT CONCAT('a0000018-0000-4000-8000-', LPAD(SUBSTRING(u.id, 25), 12, '0')), u.id, r.id, NOW(), 'seed', 0
FROM users u
JOIN roles r ON r.deleted = 0 AND r.name = CASE
    WHEN u.username LIKE 'admin0%' THEN 'ADMIN'
    WHEN u.username LIKE 'shipper0%' THEN 'SHIPPER'
    ELSE 'USER' END
WHERE u.id LIKE 'a0000001-%'
ON DUPLICATE KEY UPDATE id = user_roles.id;

COMMIT;
""")
open(OUT, "w", encoding="utf-8").write("\n".join(out))

for table in ORDER:
    print(f"{table:24s} {len(tables.get(table, []))}")
from collections import Counter
print("order status:", dict(Counter(r["status"] for r in tables["orders"])))
print("shipment status:", dict(Counter(r["status"] for r in tables["shipments"])))
