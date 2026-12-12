/*
 * Catroid: An on-device visual programming system for Android devices
 * Copyright (C) 2010-2025 The Catrobat Team
 * (<http://developer.catrobat.org/credits>)
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU Affero General Public License as
 * published by the Free Software Foundation, either version 3 of the
 * License, or (at your option) any later version.
 *
 * An additional term exception under section 7 of the GNU Affero
 * General Public License, version 3, is available at
 * http://developer.catrobat.org/license_additional_term
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU Affero General Public License for more details.
 *
 * You should have received a copy of the GNU Affero General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */
package org.catrobat.catroid.content.actions

import com.badlogic.gdx.scenes.scene2d.Action
import org.catrobat.catroid.content.Scope
import org.catrobat.catroid.content.Sprite
import org.catrobat.catroid.formulaeditor.Formula

/** Shows value / maximum as the length of the object; the bar shrinks towards its left edge. */
class SetBarAction : Action() {
    var sprite: Sprite? = null
    var scope: Scope? = null
    var value: Formula? = null
    var maximum: Formula? = null

    override fun act(delta: Float): Boolean {
        val look = sprite?.look ?: return true
        val max = maximum?.interpretFloat(scope) ?: 100f
        val current = value?.interpretFloat(scope) ?: 0f
        val ratio = if (max <= 0f) 0f else (current / max).coerceIn(0f, 1f)
        val oldScaleX = look.scaleX
        val newScaleX = look.scaleY * ratio.coerceAtLeast(MIN_RATIO)
        look.x = look.x + look.originX * (newScaleX - oldScaleX)
        look.scaleX = newScaleX
        return true
    }

    private companion object {
        const val MIN_RATIO = 0.001f
    }
}
