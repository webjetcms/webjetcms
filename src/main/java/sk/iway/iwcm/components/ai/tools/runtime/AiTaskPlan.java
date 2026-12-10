package sk.iway.iwcm.components.ai.tools.runtime;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

import sk.iway.iwcm.components.ai.chat.AiChatEntry.WriteOutcome;
import sk.iway.iwcm.components.ai.tools.runtime.AiToolProtocol.Call;

/** Display state derived from ordinary tool calls. Only the compact step marker travels with a result. */
public record AiTaskPlan(List<Step> steps) {
    public static final String LEGACY_TOOL = "ai_plan_update";

    private static final Pattern MARKER = Pattern.compile("([1-9]|1[0-2])(?::([0-9]{1,9})/([0-9]{1,9}))?");

    public record Step(String title, String status, Integer current, Integer total) {}

    private record Progress(int index, List<String> titles, Integer current, Integer total) {}

    /** Ignore malformed display hints so they cannot trigger another model decision. */
    public static String sanitize(Object value) {
        return value instanceof String marker && parse(marker) != null ? marker : null;
    }

    private static Progress parse(String marker) {
        if (marker == null || marker.length() > 1024) return null;
        String[] parts = marker.split("\\|", -1);
        var match = MARKER.matcher(parts[0]);
        if (!match.matches() || parts.length > 13) return null;
        int index = Integer.parseInt(match.group(1)) - 1;
        if (parts.length > 1 && index >= parts.length - 1) return null;
        Integer current = match.group(2) == null ? null : Integer.valueOf(match.group(2));
        Integer total = match.group(3) == null ? null : Integer.valueOf(match.group(3));
        if (current != null && current > total) return null;
        List<String> titles = new ArrayList<>();
        for (int i = 1; i < parts.length; i++) {
            if (parts[i].isBlank() || parts[i].length() > 160 || parts[i].chars().anyMatch(Character::isISOControl)) return null;
            titles.add(parts[i].strip());
        }
        return new Progress(index, titles, current, total);
    }

    /** The first marked operation supplies the list. Later operations normally send just their one-based index. */
    public static AiTaskPlan start(AiTaskPlan previous, Call call) {
        return call == null ? previous : update(previous, call.progress(), "in_progress");
    }

    /** A rejected or uncertain operation must stay visible even when the assistant gives a final answer. */
    public static AiTaskPlan finish(AiTaskPlan previous, String marker, WriteOutcome outcome) {
        String status = "completed";
        if (outcome.uncertain()) status = "unfinished";
        else if (outcome.rejected()) status = "failed";
        return update(previous, marker, status);
    }

    private static AiTaskPlan update(AiTaskPlan previous, String marker, String status) {
        Progress progress = parse(marker);
        if (progress == null) return previous;
        List<Step> old = previous == null ? List.of() : previous.steps();
        boolean revised = !progress.titles().isEmpty();
        int size = revised ? progress.titles().size() : old.size();
        if (progress.index() >= size) return previous;
        if ("completed".equals(status) && progress.current() != null && progress.current() < progress.total()) {
            status = "unfinished";
        }
        List<Step> next = new ArrayList<>(size);
        for (int i = 0; i < size; i++) {
            String title = revised ? progress.titles().get(i) : old.get(i).title();
            if (i == progress.index()) next.add(new Step(title, status, progress.current(), progress.total()));
            else if (i < old.size() && old.get(i).title().equals(title)) next.add(old.get(i));
            else next.add(new Step(title, "pending", null, null));
        }
        return new AiTaskPlan(List.copyOf(next)).withIntermediateSteps();
    }

    /** Drafting can happen between two tool calls. Advancing past a pending step acknowledges that work. */
    public AiTaskPlan withIntermediateSteps() {
        int reached = -1;
        for (int i = 0; i < steps.size(); i++) {
            String status = steps.get(i).status();
            if ("completed".equals(status) || "in_progress".equals(status)) reached = i;
        }
        List<Step> updated = new ArrayList<>(steps);
        for (int i = 0; i < reached; i++) {
            Step step = steps.get(i);
            if ("pending".equals(step.status()) && step.current() == null) {
                updated.set(i, new Step(step.title(), "completed", null, null));
            }
        }
        return updated.equals(steps) ? this : new AiTaskPlan(List.copyOf(updated));
    }

    /** Session-only chats reconstruct the card from the same observations used for tool continuation. */
    public static AiTaskPlan replay(AiToolProtocol protocol, Call pending) {
        AiTaskPlan plan = null;
        for (var result : protocol.results()) {
            if (result.progress() == null) continue;
            boolean rowReorder = protocol.definitions().stream().anyMatch(tool -> tool.name().equals(result.name()) && tool.rowReorder());
            plan = update(plan, result.progress(), "in_progress");
            plan = finish(plan, result.progress(), WriteOutcome.from(result, rowReorder));
        }
        return start(plan, pending);
    }
}
