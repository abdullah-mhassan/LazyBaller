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

import com.google.gson.JsonParseException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ModrinthVersionParserTest {

    @Test
    void parsesValidModrinthVersionsArray() {
        String json = """
                [
                  {
                    "id": "Ab12_x-Y",
                    "project_id": "lazyballer",
                    "name": "LazyBaller 0.2.0",
                    "version_number": "0.2.0",
                    "version_type": "release",
                    "status": "listed",
                    "loaders": ["fabric"],
                    "game_versions": ["26.2", "26.3"],
                    "downloads": 42,
                    "files": []
                  },
                  {
                    "id": "Cd34_z-W",
                    "version_number": "0.2.1-beta.1",
                    "version_type": "beta",
                    "status": "unlisted",
                    "loaders": ["fabric", "quilt"],
                    "game_versions": ["26.2"]
                  }
                ]
                """;

        List<ModrinthVersion> versions = ModrinthVersionParser.parseVersionsStrict(json);

        assertEquals(2, versions.size());

        ModrinthVersion first = versions.get(0);
        assertEquals("Ab12_x-Y", first.id());
        assertEquals("0.2.0", first.versionNumber());
        assertEquals("release", first.versionType());
        assertEquals("listed", first.status());
        assertTrue(first.isListed());
        assertEquals(List.of("fabric"), first.loaders());
        assertEquals(List.of("26.2", "26.3"), first.gameVersions());

        ModrinthVersion second = versions.get(1);
        assertEquals("Cd34_z-W", second.id());
        assertEquals("0.2.1-beta.1", second.versionNumber());
        assertEquals("beta", second.versionType());
        assertEquals("unlisted", second.status());
        assertFalse(second.isListed());
        assertEquals(List.of("fabric", "quilt"), second.loaders());
        assertEquals(List.of("26.2"), second.gameVersions());

        assertThrows(UnsupportedOperationException.class, () -> versions.add(first));
    }

    @Test
    void returnsEmptyListForEmptyJsonArray() {
        assertEquals(List.of(), ModrinthVersionParser.parseVersionsStrict("[]"));
        assertEquals(List.of(), ModrinthVersionParser.parseVersionsStrict("  [  ] \n"));
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {
            "   ",
            "\t\n",
            "<html>502</html>",
            "<html>502 Bad Gateway</html>",
            "{}",
            "{\"id\":\"v1\"}",
            "null",
            "123",
            "true",
            "\"string\"",
            "[1, 2",
            "[{]",
            "[] trailing",
            "[] []",
            "[unquoted]"
    })
    void throwsJsonParseExceptionForNullBlankNonArrayOrMalformedJson(String rawJson) {
        assertThrows(JsonParseException.class, () -> ModrinthVersionParser.parseVersionsStrict(rawJson));
    }

    @Test
    void skipsNullAndNonObjectEntriesInsideValidArray() {
        String json = """
                [
                  null,
                  "unexpected-string",
                  42,
                  true,
                  ["nested-array"],
                  {
                    "id": "Valid1",
                    "version_number": "0.1.1",
                    "version_type": "release",
                    "status": "listed",
                    "loaders": ["fabric"],
                    "game_versions": ["26.2"]
                  },
                  null
                ]
                """;

        List<ModrinthVersion> versions = ModrinthVersionParser.parseVersionsStrict(json);

        assertEquals(1, versions.size());
        assertEquals(
                new ModrinthVersion(
                        "Valid1",
                        "0.1.1",
                        "release",
                        "listed",
                        List.of("fabric"),
                        List.of("26.2")
                ),
                versions.get(0)
        );
    }

    @Test
    void safelyExtractsMissingNullAndWrongTypedFields() {
        String json = """
                [
                  {
                    "id": 123,
                    "version_number": null,
                    "version_type": {"bad": true},
                    "loaders": ["fabric", null, 99, true, {}, ["inner"], "quilt"],
                    "game_versions": "26.2"
                  },
                  {
                    "id": "OnlyLoadersEmpty",
                    "version_number": "0.2.0",
                    "version_type": "release",
                    "status": "listed",
                    "loaders": null,
                    "game_versions": ["26.2", null, 26.2]
                  }
                ]
                """;

        List<ModrinthVersion> versions = ModrinthVersionParser.parseVersionsStrict(json);

        assertEquals(2, versions.size());

        ModrinthVersion malformedFields = versions.get(0);
        assertEquals("", malformedFields.id());
        assertEquals("", malformedFields.versionNumber());
        assertEquals("", malformedFields.versionType());
        assertEquals("", malformedFields.status());
        assertFalse(malformedFields.isListed());
        assertEquals(List.of("fabric", "quilt"), malformedFields.loaders());
        assertEquals(List.of(), malformedFields.gameVersions());

        ModrinthVersion partialFields = versions.get(1);
        assertEquals("OnlyLoadersEmpty", partialFields.id());
        assertEquals(List.of(), partialFields.loaders());
        assertEquals(List.of("26.2"), partialFields.gameVersions());
    }
}
