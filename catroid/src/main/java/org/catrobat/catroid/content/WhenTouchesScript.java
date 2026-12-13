/*
 * Catroid: An on-device visual programming system for Android devices
 * Copyright (C) 2010-2025  The Catrobat Team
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
package org.catrobat.catroid.content;

import org.catrobat.catroid.content.bricks.ScriptBrick;
import org.catrobat.catroid.content.bricks.WhenTouchesBrick;
import org.catrobat.catroid.content.eventids.EventId;
import org.catrobat.catroid.content.eventids.WhenTouchesEventId;

public class WhenTouchesScript extends Script {

	private static final long serialVersionUID = 1L;

	// Valor guardado cuando se elige "el borde" en la lista.
	public static final String EDGE_TARGET = "\u0001edge";

	// Vacío = cualquier objeto.
	private String targetName = "";

	public WhenTouchesScript() {
	}

	public WhenTouchesScript(String targetName) {
		setTargetName(targetName);
	}

	@Override
	public ScriptBrick getScriptBrick() {
		if (scriptBrick == null) {
			scriptBrick = new WhenTouchesBrick(this);
		}
		return scriptBrick;
	}

	public String getTargetName() {
		return targetName == null ? "" : targetName;
	}

	public void setTargetName(String targetName) {
		this.targetName = targetName == null ? "" : targetName;
	}

	public boolean isEdgeTarget() {
		return EDGE_TARGET.equals(getTargetName());
	}

	@Override
	public EventId createEventId(Sprite sprite) {
		return new WhenTouchesEventId(getTargetName());
	}
}
