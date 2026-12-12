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
import org.catrobat.catroid.content.actions.PlayAnimationAction
import org.catrobat.catroid.content.bricks.Brick.BrickField
import org.catrobat.catroid.content.bricks.Brick.FormulaField
import org.catrobat.catroid.formulaeditor.Formula

class PlayAnimationBrick : FormulaBrick() {

    companion object {
        private const val serialVersionUID = 1L
    }

    init {
        addAllowedBrickField(BrickField.STRING, R.id.brick_play_animation_name_input)
        addAllowedBrickField(BrickField.STEPS, R.id.brick_play_animation_fps_input)
        addAllowedBrickField(BrickField.TIMES_TO_REPEAT, R.id.brick_play_animation_loop_input)
        setFormulaWithBrickField(BrickField.STRING, Formula("idle"))
        setFormulaWithBrickField(BrickField.STEPS, Formula(10))
        setFormulaWithBrickField(BrickField.TIMES_TO_REPEAT, Formula(1))
    }

    override fun getDefaultBrickField(): FormulaField = BrickField.STRING

    override fun getViewResource(): Int = R.layout.brick_play_animation

    override fun addActionToSequence(sprite: Sprite, sequence: ScriptSequenceAction) {
        sequence.addAction(
            PlayAnimationAction().also {
                it.sprite = sprite
                it.scope = Scope(ProjectManager.getInstance().currentProject, sprite, sequence)
                it.name = getFormulaWithBrickField(BrickField.STRING)
                it.fps = getFormulaWithBrickField(BrickField.STEPS)
                it.loop = getFormulaWithBrickField(BrickField.TIMES_TO_REPEAT)
            }
        )
    }
}
