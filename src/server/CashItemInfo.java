package server;

public class CashItemInfo {

    /** itemid / 10000 of a package, whose contents are in CashPackage.img. */
    private static final int PACKAGE_ITEM = 910;

    private int itemId;
    private int count;
    private int price;
    private int sn;
    private int expire;
    private int gender;
    private boolean onSale;
    /** Whether Commodity.img states the gender, or {@link #gender} is our default. */
    private boolean genderStated;

    public CashItemInfo(int itemId, int count, int price, int sn, int expire, int gender, boolean sale) {
        this(itemId, count, price, sn, expire, gender, sale, false);
    }

    public CashItemInfo(int itemId, int count, int price, int sn, int expire, int gender, boolean sale, boolean genderStated) {
        this.itemId = itemId;
        this.count = count;
        this.price = price;
        this.sn = sn;
        this.expire = expire;
        this.gender = gender;
        this.onSale = sale;
        this.genderStated = genderStated;
    }

    public static boolean isPackage(int itemId) {
        return itemId / 10000 == PACKAGE_ITEM;
    }

    public int getId() {
        return itemId;
    }

    public int getCount() {
        return count;
    }

    public int getPrice() {
        return price;
    }

    public int getSN() {
        return sn;
    }

    public int getPeriod() {
        return expire;
    }

    public int getGender() {
        return gender;
    }

    public boolean onSale() {
        return onSale || (CashItemFactory.getInstance().getModInfo(sn) != null && CashItemFactory.getInstance().getModInfo(sn).showUp);
    }

    /** Whether the cash shop sells it to a character of gender {@code g}; {@code tms.NoCashGenderLimit} lifts the check. */
    public boolean genderEquals(int g) {
        return g == this.gender || this.gender == 2 || ClientOptions.isOn(ClientOptions.Option.NO_CASH_GENDER_LIMIT);
    }

    public static class CashModInfo {

        /** Serials of the client's event category: 80000000 to 89999999. */
        private static final int EVENT_CATEGORY = 8;

        /**
         * Whether an item has a price to be sold for. Without one it would be free.
         *
         * <p>An event item only counts when cashshop_modified_items gives it a price
         * of its own. Commodity.img has some 800 of them, mostly ordinary potions,
         * scrolls and chairs that official events gave away, and the client has no
         * tab for them: it scatters them at random over all the others.
         *
         * @param discountPrice the price in cashshop_modified_items; 0 means the
         *        one of Commodity.img applies
         * @param wzPrice the price in Commodity.img
         */
        public static boolean hasPrice(final int sn, final int discountPrice, final int wzPrice) {
            return discountPrice > 0 || (wzPrice > 0 && sn / 10000000 != EVENT_CATEGORY);
        }

        /** The flag of {@link #showUp}. */
        public static final int FLAG_ON_SALE = 0x400;

        public int discountPrice, mark, priority, sn, itemid, flags, period, gender, count, meso, unk_1, unk_2, unk_3, extra_flags;
        public boolean showUp, packagez;
        private CashItemInfo cii;

        public CashModInfo(int sn, int discount, int mark, boolean show, int itemid, int priority, boolean packagez, int period, int gender, int count, int meso, int unk_1, int unk_2, int unk_3, int extra_flags) {
            this.sn = sn;
            this.itemid = itemid;
            this.discountPrice = discount;
            this.mark = mark; //0 = new, 1 = sale, 2 = hot, 3 = event
            this.showUp = show;
            this.priority = priority;
            this.packagez = packagez;
            this.period = period;
            this.gender = gender;
            this.count = count;
            this.meso = meso;
            this.unk_1 = unk_1; //0 = doesn't have, 1 = has, but false, 2 = has and true
            this.unk_2 = unk_2;
            this.unk_3 = unk_3;
            this.extra_flags = extra_flags;
            this.flags = extra_flags;

            if (this.itemid > 0) {
                this.flags |= 0x1;
            }
            if (this.count > 0) {
                this.flags |= 0x2;
            }
            if (this.discountPrice > 0) {
                this.flags |= 0x4;
            }
            if (this.unk_1 > 0) {
                this.flags |= 0x8;
            }
            if (this.priority >= 0) {
                this.flags |= 0x10;
            }
            if (this.period > 0) {
                this.flags |= 0x20;
            }
            //0x40 = ?
            if (this.meso > 0) {
                this.flags |= 0x80;
            }
            if (this.unk_2 > 0) {
                this.flags |= 0x100;
            }
            if (this.gender >= 0) {
                this.flags |= 0x200;
            }
            if (this.showUp) {
                this.flags |= FLAG_ON_SALE;
            }
            if (this.mark >= -1 || this.mark <= 3) {
                this.flags |= 0x800;
            }
            if (this.unk_3 > 0) {
                this.flags |= 0x1000;
            }
            //0x2000, 0x4000, 0x8000 - ?
            if (this.packagez) {
                this.flags |= 0x10000;
            }
        }

        /**
         * The flags this row is sent with: {@link #flags} minus every field
         * whose value the client already has in its own Commodity.img. A field
         * whose flag is absent keeps its WZ value on the client, so the item
         * looks the same and the row is shorter - which matters, because all of
         * them have to fit into one packet (see {@code MTSCSPacket.warpCS}).
         *
         * <p>Two fields are left out because of what the client assumes when its
         * Commodity.img does not have them, as none of ours has a Class: a
         * negative mark is the client's own "no label" (-1), and the 0 that
         * {@code CashShopDumper} writes into mark and priority means nothing was
         * chosen. An entry without a Gender gets -1 on the client, so a gender is
         * only left out when Commodity.img really states the same one.
         *
         * <p>Fields {@code extra_flags} asks for explicitly are always sent.
         *
         * @param wz the item as Commodity.img has it, or null
         */
        public int wireFlags(final CashItemInfo wz) {
            if (wz == null || wz.itemId <= 0) { // nothing to compare with
                return flags;
            }
            int known = 0;
            if (itemid == wz.itemId) {
                known |= 0x1;
            }
            if (count == wz.count) {
                known |= 0x2;
            }
            if (discountPrice == wz.price) {
                known |= 0x4;
            }
            if (period == wz.expire) {
                known |= 0x20;
            }
            if (wz.genderStated && gender == wz.gender) {
                known |= 0x200;
            }
            if (mark < 0) {
                known |= 0x800;
            }
            if (isDumped()) {
                known |= 0x10 | 0x800;
            }
            return flags & ~(known & ~extra_flags);
        }

        /**
         * True for a row that looks like {@code tools.wztosql.CashShopDumper}
         * wrote it. The dumper puts 0 in both columns, the hand-made rows use
         * -2 and -1. These are the first to go when the shop does not fit.
         */
        public boolean isDumped() {
            return mark == 0 && priority == 0;
        }

        public CashItemInfo toCItem(CashItemInfo backup) {
            if (cii != null) {
                return cii;
            }
            final int item, c, price, expire, gen;
            final boolean onSale;
            if (itemid <= 0) {
                item = (backup == null ? 0 : backup.getId());
            } else {
                item = itemid;
            }
            if (count <= 0) {
                c = (backup == null ? 0 : backup.getCount());
            } else {
                c = count;
            }
            if (meso <= 0) {
                if (discountPrice <= 0) {
                    price = (backup == null ? 0 : backup.getPrice());
                } else {
                    price = discountPrice;
                }
            } else {
                price = meso;
            }
            if (period <= 0) {
                expire = (backup == null ? 0 : backup.getPeriod());
            } else {
                expire = period;
            }
            if (gender < 0) {
                gen = (backup == null ? 0 : backup.getGender());
            } else {
                gen = gender;
            }
            if (!showUp) {
                onSale = (backup == null ? false : backup.onSale());
            } else {
                onSale = showUp;
            }

            cii = new CashItemInfo(item, c, price, sn, expire, gen, onSale);
            return cii;
        }
    }
}
