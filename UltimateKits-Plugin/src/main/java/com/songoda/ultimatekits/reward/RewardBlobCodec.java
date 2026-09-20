package com.songoda.ultimatekits.reward;

import com.songoda.ultimatekits.api.kit.KitItem;
import com.songoda.ultimatekits.api.kit.RewardOptions;
import com.songoda.ultimatekits.kit.ItemCodec;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Encodes the rewards of one owed kit into the single blob column of a {@link PendingRewardEntity}.
 */
public final class RewardBlobCodec {

    private static final int FORMAT_VERSION = 1;
    private static final byte ITEM = 0;
    private static final byte COMMAND = 1;
    private static final byte MONEY = 2;

    private final ItemCodec items;

    public RewardBlobCodec(ItemCodec items) {
        this.items = items;
    }

    public byte[] encode(List<KitItem> rewards) {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (DataOutputStream out = new DataOutputStream(bytes)) {
            out.writeInt(FORMAT_VERSION);
            out.writeInt(rewards.size());
            for (KitItem reward : rewards) {
                writeReward(out, reward);
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return bytes.toByteArray();
    }

    public List<KitItem> decode(byte[] blob) {
        try (DataInputStream in = new DataInputStream(new ByteArrayInputStream(blob))) {
            int version = in.readInt();
            if (version != FORMAT_VERSION) {
                throw new IllegalArgumentException("unsupported pending reward format: " + version);
            }
            int count = in.readInt();
            List<KitItem> rewards = new ArrayList<>(count);
            for (int i = 0; i < count; i++) {
                rewards.add(readReward(in));
            }
            return List.copyOf(rewards);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private void writeReward(DataOutputStream out, KitItem reward) throws IOException {
        if (reward instanceof KitItem.ItemReward item) {
            out.writeByte(ITEM);
            writeBytes(out, items.encode(item.item()));
        } else if (reward instanceof KitItem.CommandReward command) {
            out.writeByte(COMMAND);
            out.writeUTF(command.command());
        } else if (reward instanceof KitItem.MoneyReward money) {
            out.writeByte(MONEY);
            out.writeUTF(money.amount().toPlainString());
        } else {
            throw new IllegalArgumentException("unknown reward kind: " + reward.getClass().getName());
        }
        writeOptions(out, reward.options());
    }

    private KitItem readReward(DataInputStream in) throws IOException {
        byte kind = in.readByte();
        return switch (kind) {
            case ITEM -> new KitItem.ItemReward(items.decode(readBytes(in)), readOptions(in));
            case COMMAND -> new KitItem.CommandReward(in.readUTF(), readOptions(in));
            case MONEY -> new KitItem.MoneyReward(new BigDecimal(in.readUTF()), readOptions(in));
            default -> throw new IllegalArgumentException("unknown pending reward kind: " + kind);
        };
    }

    private void writeOptions(DataOutputStream out, RewardOptions options) throws IOException {
        out.writeInt(options.chancePercent());
        writeBytes(out, options.displayItem().map(items::encode).orElse(null));
        writeText(out, options.displayName().orElse(null));
        writeText(out, options.displayLore().orElse(null));
    }

    private RewardOptions readOptions(DataInputStream in) throws IOException {
        int chance = in.readInt();
        byte[] displayItem = readBytes(in);
        return new RewardOptions(chance, Optional.ofNullable(displayItem).map(items::decode),
                readText(in), readText(in));
    }

    private static void writeBytes(DataOutputStream out, byte[] value) throws IOException {
        out.writeInt(value == null ? -1 : value.length);
        if (value != null) {
            out.write(value);
        }
    }

    private static byte[] readBytes(DataInputStream in) throws IOException {
        int length = in.readInt();
        if (length < 0) {
            return null;
        }
        return in.readNBytes(length);
    }

    private static void writeText(DataOutputStream out, String value) throws IOException {
        out.writeBoolean(value != null);
        if (value != null) {
            out.writeUTF(value);
        }
    }

    private static Optional<String> readText(DataInputStream in) throws IOException {
        return in.readBoolean() ? Optional.of(in.readUTF()) : Optional.empty();
    }
}
