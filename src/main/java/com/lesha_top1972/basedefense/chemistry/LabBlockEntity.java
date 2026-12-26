package com.lesha_top1972.basedefense.chemistry;

import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.entity.player.*;
import net.minecraft.inventory.*;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.network.PacketByteBuf;
import net.fabricmc.fabric.api.screenhandler.v1.ExtendedScreenHandlerFactory;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.screen.*;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.*;
import net.minecraft.text.Text;
import net.minecraft.util.ItemScatterer;
import net.minecraft.util.collection.DefaultedList;
import net.minecraft.util.math.*;
import net.minecraft.world.World;
import java.util.*;

/** All jobs, inventory changes and discovery writes occur on the logical server.
 * Reservation is persisted separately: breaking a working device returns its inputs, never its pending outputs. */
public final class LabBlockEntity extends BlockEntity implements SidedInventory, ExtendedScreenHandlerFactory {
    public static final int INPUT = 0, SECOND = 1, FIRST_OUTPUT = 2, SIZE = 14;
    public static final int READY = 0, NEED_INPUT = 1, NEED_ANALYSIS = 2, INVALID = 3, EMPTY_OUTPUTS = 4, WORKING = 5, ALREADY_ANALYZED = 6;
    private final DefaultedList<ItemStack> items = DefaultedList.ofSize(SIZE, ItemStack.EMPTY);
    private final DefaultedList<ItemStack> escrow = DefaultedList.ofSize(2, ItemStack.EMPTY);
    private final DefaultedList<ItemStack> pending = DefaultedList.ofSize(SIZE - FIRST_OUTPUT, ItemStack.EMPTY);
    private int remaining, total;
    private String analysis = "", experiment = "";
    private record Plan(List<ItemStack> outputs, String analysis, String experiment) {}
    public LabBlockEntity(BlockPos pos, BlockState state) { super(LabEquipment.ENTITY, pos, state); }
    public LabEquipment.Kind kind() { return ((LabBlock)getCachedState().getBlock()).kind(); }
    public boolean running() { return remaining > 0; }
    public int remaining() { return remaining; }
    public int total() { return total; }
    private boolean outputsEmpty() {
        for (int i = FIRST_OUTPUT; i < SIZE; i++) if (!items.get(i).isEmpty()) return false;
        return true;
    }
    private ChemistryJournalState knowledge() {
        return world instanceof ServerWorld server ? ChemistryJournalState.get(server.getServer()) : null;
    }
    public static boolean accepts(LabEquipment.Kind kind, int slot, ItemStack stack) {
        if (slot == SECOND) return kind == LabEquipment.Kind.REACTION && LabData.substanceId(stack) != null;
        if (slot != INPUT) return false;
        if (kind == LabEquipment.Kind.REACTION) return LabData.substanceId(stack) != null;
        String id = LabData.sourceId(stack);
        LabData.Source source = LabData.source(id);
        if (source == null) return false;
        return switch (kind) {
            case ANALYZER -> true;
            case MORTAR -> LabData.mineral(id) && !stack.isOf(LabData.POWDER);
            case FILTER -> source.separator() == kind && (!LabData.mineral(id) || stack.isOf(LabData.POWDER));
            default -> source.separator() == kind;
        };
    }
    public int status() {
        if (running()) return WORKING;
        if (!outputsEmpty()) return EMPTY_OUTPUTS;
        ItemStack a = items.get(INPUT), b = items.get(SECOND);
        if (a.isEmpty() || (kind() == LabEquipment.Kind.REACTION && b.isEmpty())) return NEED_INPUT;
        if (!accepts(kind(), INPUT, a) || (!b.isEmpty() && !accepts(kind(), SECOND, b))) return INVALID;
        if (kind() == LabEquipment.Kind.REACTION) return READY;
        String id = LabData.sourceId(a);
        ChemistryJournalState book = knowledge();
        if (book == null) return INVALID;
        if (kind() == LabEquipment.Kind.ANALYZER) return book.analyzed(id) ? ALREADY_ANALYZED : READY;
        if (kind() != LabEquipment.Kind.MORTAR && !book.analyzed(id)) return NEED_ANALYSIS;
        return READY;
    }
    private Plan plan() {
        ItemStack a = items.get(INPUT), b = items.get(SECOND);
        if (kind() == LabEquipment.Kind.REACTION) {
            LabData.Experiment result = LabData.experiment(a, b);
            return result == null ? new Plan(List.of(LabData.product("mixed_residue")), "", "")
                    : new Plan(List.of(LabData.product(result.output())), "", result.id());
        }
        String id = LabData.sourceId(a);
        if (kind() == LabEquipment.Kind.ANALYZER) return new Plan(List.of(a.copyWithCount(1)), id, "");
        if (kind() == LabEquipment.Kind.MORTAR) return new Plan(List.of(LabData.powder(id)), "", "");
        List<ItemStack> out = new ArrayList<>();
        for (String component : LabData.source(id).components()) out.add(LabData.product(component));
        ItemStack container = LabData.returnedContainer(a);
        if (!container.isEmpty()) out.add(container);
        return new Plan(out, "", "");
    }
    public boolean start(ServerPlayerEntity player) {
        if (!(world instanceof ServerWorld server) || !canPlayerUse(player) || !player.canModifyBlocks()
                || !world.canPlayerModifyAt(player, pos) || status() != READY) return false;
        Plan recipe = plan();
        if (recipe.outputs().size() > pending.size() || recipe.outputs().size() > LabLayout.of(kind()).outputs().length) return false;
        if (!recipe.analysis().isEmpty()) {
            ChemistryJournalState book = knowledge();
            if (book.acquire(recipe.analysis(), player)) ChemistryJournalState.broadcast(server.getServer(), book);
        }
        escrow.set(0, items.get(INPUT).split(1));
        if (kind() == LabEquipment.Kind.REACTION) escrow.set(1, items.get(SECOND).split(1));
        for (int i = 0; i < recipe.outputs().size(); i++) pending.set(i, recipe.outputs().get(i));
        analysis = recipe.analysis(); experiment = recipe.experiment();
        total = remaining = kind().ticks;
        active(true);
        server.playSound(null, pos, LabEquipment.sound(kind()), SoundCategory.BLOCKS, .65f, 1f);
        markDirty();
        return true;
    }
    private void active(boolean value) {
        if (world != null && getCachedState().get(LabBlock.ACTIVE) != value)
            world.setBlockState(pos, getCachedState().with(LabBlock.ACTIVE, value), net.minecraft.block.Block.NOTIFY_ALL);
    }
    public static void tick(World world, BlockPos pos, BlockState state, LabBlockEntity lab) {
        if (!(world instanceof ServerWorld server)) return;
        if (!lab.running()) { if (state.get(LabBlock.ACTIVE)) lab.active(false); return; }
        if (!state.get(LabBlock.ACTIVE)) lab.active(true);
        if (lab.remaining % 20 == 0) {
            lab.markDirty();
            var particle = switch (lab.kind()) {
                case MORTAR -> ParticleTypes.POOF;
                case FRACTIONATOR -> ParticleTypes.CLOUD;
                case FILTER, CENTRIFUGE -> ParticleTypes.SPLASH;
                default -> ParticleTypes.ELECTRIC_SPARK;
            };
            server.spawnParticles(particle, pos.getX()+.5, pos.getY()+.82, pos.getZ()+.5, 2, .19, .09, .19, .008);
            if (lab.remaining != lab.total && lab.remaining % 60 == 0)
                server.playSound(null, pos, LabEquipment.sound(lab.kind()), SoundCategory.BLOCKS, .3f, 1f);
        }
        if (--lab.remaining <= 0) lab.finish(server);
    }
    private void finish(ServerWorld server) {
        // Only output slots are accessible for extraction during operation; they cannot receive items.
        for (int i = 0; i < pending.size(); i++) {
            ItemStack value = pending.get(i);
            if (value.isEmpty()) continue;
            if (items.get(FIRST_OUTPUT + i).isEmpty()) items.set(FIRST_OUTPUT + i, value);
            else ItemScatterer.spawn(server, pos.getX()+.5, pos.getY()+1, pos.getZ()+.5, value);
        }
        ChemistryJournalState book = knowledge();
        boolean changed = (!analysis.isEmpty() && book.recordAnalysis(analysis));
        changed |= !experiment.isEmpty() && book.recordExperiment(experiment);
        if (changed) ChemistryJournalState.broadcast(server.getServer(), book);
        escrow.clear(); pending.clear(); analysis = experiment = "";
        remaining = total = 0;
        active(false); markDirty();
        server.playSound(null, pos, SoundEvents.BLOCK_NOTE_BLOCK_PLING.value(), SoundCategory.BLOCKS, .55f, 1.45f);
        server.spawnParticles(ParticleTypes.END_ROD, pos.getX()+.5, pos.getY()+.95, pos.getZ()+.5, 5, .22,.1,.22,.018);
    }
    public void dropAll(World world, BlockPos pos) {
        ItemScatterer.spawn(world, pos, this);
        ItemScatterer.spawn(world, pos, escrow);
        escrow.clear(); pending.clear();
    }
    public Text getDisplayName() { return Text.translatable("block.basedefense."+kind().blockId()); }
    @Override public void writeScreenOpeningData(ServerPlayerEntity player, PacketByteBuf buf) { buf.writeEnumConstant(kind()); }
    @Override public ScreenHandler createMenu(int syncId, PlayerInventory inventory, PlayerEntity player) {
        return new LabScreenHandler(syncId, inventory, this);
    }
    @Override public int size() { return SIZE; }
    @Override public boolean isEmpty() { return items.stream().allMatch(ItemStack::isEmpty); }
    @Override public ItemStack getStack(int slot) { return items.get(slot); }
    @Override public ItemStack removeStack(int slot, int count) { ItemStack s = Inventories.splitStack(items,slot,count); if (!s.isEmpty()) markDirty(); return s; }
    @Override public ItemStack removeStack(int slot) { ItemStack s = Inventories.removeStack(items,slot); if (!s.isEmpty()) markDirty(); return s; }
    @Override public void setStack(int slot, ItemStack stack) { items.set(slot,stack); markDirty(); }
    @Override public boolean canPlayerUse(PlayerEntity player) { return Inventory.canPlayerUse(this,player); }
    @Override public void clear() { items.clear(); markDirty(); }
    @Override public boolean isValid(int slot, ItemStack stack) { return !running() && accepts(kind(),slot,stack); }
    @Override public int[] getAvailableSlots(Direction side) {
        if (side == Direction.DOWN) { int[] a = new int[SIZE-FIRST_OUTPUT]; for(int i=0;i<a.length;i++) a[i]=i+FIRST_OUTPUT; return a; }
        return kind() == LabEquipment.Kind.REACTION ? new int[]{INPUT,SECOND} : new int[]{INPUT};
    }
    @Override public boolean canInsert(int slot, ItemStack stack, Direction side) { return isValid(slot,stack); }
    @Override public boolean canExtract(int slot, ItemStack stack, Direction side) { return slot >= FIRST_OUTPUT && !running(); }
    @Override protected void writeNbt(NbtCompound nbt) {
        super.writeNbt(nbt); Inventories.writeNbt(nbt,items);
        NbtCompound reserved = new NbtCompound(), result = new NbtCompound();
        Inventories.writeNbt(reserved,escrow); Inventories.writeNbt(result,pending);
        nbt.put("Escrow",reserved); nbt.put("Pending",result);
        nbt.putInt("Remaining",remaining); nbt.putInt("Total",total);
        nbt.putString("Analysis",analysis); nbt.putString("Experiment",experiment);
    }
    @Override public void readNbt(NbtCompound nbt) {
        super.readNbt(nbt); items.clear(); escrow.clear(); pending.clear();
        Inventories.readNbt(nbt,items); Inventories.readNbt(nbt.getCompound("Escrow"),escrow);
        Inventories.readNbt(nbt.getCompound("Pending"),pending);
        remaining = MathHelper.clamp(nbt.getInt("Remaining"),0,kind().ticks);
        total = MathHelper.clamp(nbt.getInt("Total"),0,kind().ticks);
        analysis = nbt.getString("Analysis"); experiment = nbt.getString("Experiment");
    }
}
