package com.aristomenis.rareity.client.tarantula;

/** Names and skins verified against Hypixel item data and NEU's captured item NBT. */
public enum TarantulaDrop {
    PRIMORDIAL_SHARD("primordial_shard", "Primordial Shard", "SHARD_PRIMORDIAL", 0xFFAA00, "5c85ba89e5ad46a9b5a9f5c5e192c955c5ea31ea5422cc5a4b27b64793fe51cd"),
    PARAGON_SHARD("paragon_shard", "Paragon Shard", "SHARD_PARAGON", 0xFFAA00, "75b449420f3c1891bf663c0623f1210bbbe066866cdc4c8da1cd1f9cbfa1eee"),
    FLY_SWATTER("fly_swatter", "Fly Swatter", "FLY_SWATTER", 0xAA00AA, null),
    TARANTULA_TALISMAN("tarantula_talisman", "Tarantula Talisman", "TARANTULA_TALISMAN", 0xAA00AA, "2f0f123f10c9a19665d5561792d2c9aea067418a0f92dc20490dade70ed38cb1"),
    VIAL_OF_VENOM("vial_of_venom", "Vial of Venom", "VIAL_OF_VENOM", 0xAA00AA, "778067c034da7bfe4988e0bf515b0499f8ac2c992fd7fd0606fa02259f5a8c6f"),
    SHRIVELED_WASP("shriveled_wasp", "Shriveled Wasp", "SHRIVELED_WASP", 0xFFAA00, "1ddc903ba80f44000fecef7cccf27fae6f0dcb2d094c567592bf2c1db4b2e970"),
    DIGESTED_MOSQUITO("digested_mosquito", "Digested Mosquito", "DIGESTED_MOSQUITO", 0xFFAA00, null),
    ENSNARED_SNAIL("ensnared_snail", "Ensnared Snail", "ENSNARED_SNAIL", 0xFFAA00, "64532b7e0fbd976d559fbb218d9f4e53c9354f68b1f363c0482127092724274d"),
    PRIMORDIAL_EYE("primordial_eye", "Primordial Eye", "PRIMORDIAL_EYE", 0xFFAA00, "aad44b4c4635648d5bd21210dcb6b314d489dcd75bc7932c5690e12d88982a34"),
    BRICK_RED_DYE("brick_red_dye", "Brick Red Dye", "DYE_BRICK_RED", 0xFF5555, "ce113198a558946ae36e880db9c51857221b2cbec09f4ff5192e1385e8f8ec2a");

    public final String command, displayName, itemId, skinHash;
    public final int color;

    TarantulaDrop(String command, String displayName, String itemId, int color, String skinHash) {
        this.command = command;
        this.displayName = displayName;
        this.itemId = itemId;
        this.color = color;
        this.skinHash = skinHash;
    }
}
