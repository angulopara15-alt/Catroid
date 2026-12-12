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
package org.catrobat.catroid.content.bricks

import org.catrobat.catroid.ProjectManager
import org.catrobat.catroid.R
import org.catrobat.catroid.content.Scope
import org.catrobat.catroid.content.Sprite
import org.catrobat.catroid.content.actions.ScriptSequenceAction
import org.catrobat.catroid.content.actions.SetBarAction
import org.catrobat.catroid.content.bricks.Brick.BrickField
import org.catrobat.catroid.content.bricks.Brick.FormulaField
import org.catrobat.catroid.formulaeditor.Formula

class SetBarBrick : FormulaBrick() {

    companion object {
        private const val serialVersionUID = 1L
    }

    init {
        addAllowedBrickField(BrickField.SIZE, R.id.brick_set_bar_value_input)
        addAllowedBrickField(BrickField.SIZE_CHANGE, R.id.brick_set_bar_max_input)
        setFormulaWithBrickField(BrickField.SIZE, Formula(100))
        setFormulaWithBrickField(BrickField.SIZE_CHANGE, Formula(100))
    }

    override fun getDefaultBrickField(): FormulaField = BrickField.SIZE

    override fun getViewResource(): Int = R.layout.brick_set_bar

    override fun addActionToSequence(sprite: Sprite, sequence: ScriptSequenceAction) {
        sequence.addAction(
            SetBarAction().also {
                it.sprite = sprite
                it.scope = Scope(ProjectManager.getInstance().currentProject, sprite, sequence)
                it.value = getFormulaWithBrickField(BrickField.SIZE)
                it.maximum = getFormulaWithBrickField(BrickField.SIZE_CHANGE)
            }
        )
    }
}
