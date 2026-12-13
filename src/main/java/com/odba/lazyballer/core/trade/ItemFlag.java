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

package com.odba.lazyballer.core.trade;

public record ItemFlag(Severity severity, String label, String detail) {

    public enum Severity {
        DANGER,
        WARNING,
        INFO
    }

    public ItemFlag {
        severity = severity == null ? Severity.INFO : severity;
        label = label == null ? "" : label;
        detail = detail == null ? "" : detail;
    }
}
