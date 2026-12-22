package ch.oliumbi.platform.jublawoma.members;

import ch.oliumbi.platform.assets.api.ImageSummary;

public record MemberSummary(String id, String name, String groupName, boolean leadership, ImageSummary image) {
}
