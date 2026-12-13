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

import java.util.List;

public record ItemInspectionResult(List<ItemFlag> flags, List<String> upgradeTags) {

    public ItemInspectionResult {
        flags = flags == null ? List.of() : List.copyOf(flags);
        upgradeTags = upgradeTags == null ? List.of() : List.copyOf(upgradeTags);
    }

    public boolean hasDanger() {
        return flags.stream().anyMatch(flag -> flag.severity() == ItemFlag.Severity.DANGER);
    }

    public boolean hasWarning() {
        return flags.stream().anyMatch(flag -> flag.severity() == ItemFlag.Severity.WARNING);
    }
}
