package ch.oliumbi.platform.jublawoma.api;

import ch.oliumbi.platform.assets.ImageSummary;

public record MemberSummary(String id, String name, String groupName, boolean leadership, ImageSummary image) {
}
