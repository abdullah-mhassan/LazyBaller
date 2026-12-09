/*
 * Copyright (C) 2026 Odba
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */

package com.odba.lazyballer.core.update;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import com.google.gson.JsonSyntaxException;
import com.google.gson.Strictness;
import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;

import java.io.IOException;
import java.io.StringReader;
import java.util.ArrayList;
import java.util.List;

public final class ModrinthVersionParser {

    private ModrinthVersionParser() {
    }

    public static List<ModrinthVersion> parseVersionsStrict(String json) {
        if (json == null || json.isBlank()) {
            throw new JsonParseException("Modrinth version payload is null or blank");
        }

        JsonReader reader = new JsonReader(new StringReader(json));
        reader.setStrictness(Strictness.STRICT);
        JsonElement root = JsonParser.parseReader(reader);
        try {
            if (reader.peek() != JsonToken.END_DOCUMENT) {
                throw new JsonSyntaxException("Unexpected trailing JSON content");
            }
        } catch (IOException e) {
            throw new JsonSyntaxException(e);
        }
        if (root == null || !root.isJsonArray()) {
            throw new JsonParseException("Expected top-level JSON array for Modrinth versions");
        }

        JsonArray array = root.getAsJsonArray();
        if (array.isEmpty()) {
            return List.of();
        }

        List<ModrinthVersion> versions = new ArrayList<>(array.size());
        for (JsonElement element : array) {
            if (element == null || !element.isJsonObject()) {
                continue;
            }
            JsonObject obj = element.getAsJsonObject();
            String id = extractString(obj, "id");
            String versionNumber = extractString(obj, "version_number");
            String versionType = extractString(obj, "version_type");
            String status = extractString(obj, "status");
            List<String> loaders = extractStringList(obj, "loaders");
            List<String> gameVersions = extractStringList(obj, "game_versions");
            versions.add(new ModrinthVersion(id, versionNumber, versionType, status, loaders, gameVersions));
        }
        return List.copyOf(versions);
    }

    private static String extractString(JsonObject obj, String memberName) {
        JsonElement element = obj.get(memberName);
        if (element == null || !element.isJsonPrimitive()) {
            return "";
        }
        JsonPrimitive primitive = element.getAsJsonPrimitive();
        return primitive.isString() ? primitive.getAsString() : "";
    }

    private static List<String> extractStringList(JsonObject obj, String memberName) {
        JsonElement element = obj.get(memberName);
        if (element == null || !element.isJsonArray()) {
            return List.of();
        }
        JsonArray array = element.getAsJsonArray();
        if (array.isEmpty()) {
            return List.of();
        }
        List<String> values = new ArrayList<>(array.size());
        for (JsonElement item : array) {
            if (item != null && item.isJsonPrimitive()) {
                JsonPrimitive primitive = item.getAsJsonPrimitive();
                if (primitive.isString()) {
                    values.add(primitive.getAsString());
                }
            }
        }
        return List.copyOf(values);
    }
}
