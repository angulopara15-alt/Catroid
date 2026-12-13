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
package org.catrobat.catroid.content.bricks;

import android.content.Context;
import android.view.View;

import org.catrobat.catroid.ProjectManager;
import org.catrobat.catroid.R;
import org.catrobat.catroid.common.Nameable;
import org.catrobat.catroid.content.Script;
import org.catrobat.catroid.content.Sprite;
import org.catrobat.catroid.content.WhenTouchesScript;
import org.catrobat.catroid.content.actions.ScriptSequenceAction;
import org.catrobat.catroid.content.bricks.brickspinner.BrickSpinner;
import org.catrobat.catroid.content.bricks.brickspinner.StringOption;

import java.util.ArrayList;
import java.util.List;

import androidx.annotation.Nullable;

public class WhenTouchesBrick extends ScriptBrickBaseType implements BrickSpinner.OnItemSelectedListener<Sprite> {

	private static final long serialVersionUID = 1L;

	private WhenTouchesScript script;

	private transient BrickSpinner<Sprite> spinner;
	private transient StringOption anyOption;
	private transient StringOption edgeOption;

	public WhenTouchesBrick() {
		this(new WhenTouchesScript());
	}

	public WhenTouchesBrick(WhenTouchesScript script) {
		script.setScriptBrick(this);
		commentedOut = script.isCommentedOut();
		this.script = script;
	}

	@Override
	public BrickBaseType clone() throws CloneNotSupportedException {
		WhenTouchesBrick clone = (WhenTouchesBrick) super.clone();
		clone.script = (WhenTouchesScript) script.clone();
		clone.script.setScriptBrick(clone);
		clone.spinner = null;
		clone.anyOption = null;
		clone.edgeOption = null;
		return clone;
	}

	@Override
	public int getViewResource() {
		return R.layout.brick_when_touches;
	}

	@Override
	public View getView(Context context) {
		super.getView(context);

		anyOption = new StringOption(context.getString(R.string.brick_when_touches_any));
		edgeOption = new StringOption(context.getString(R.string.brick_when_touches_edge));

		List<Nameable> items = new ArrayList<>();
		items.add(anyOption);
		items.add(edgeOption);

		Sprite currentSprite = ProjectManager.getInstance().getCurrentSprite();
		for (Sprite sprite : ProjectManager.getInstance().getCurrentlyEditedScene().getSpriteList()) {
			if (sprite != currentSprite && !sprite.isBackgroundSprite()) {
				items.add(sprite);
			}
		}

		spinner = new BrickSpinner<>(R.id.brick_when_touches_spinner, view, items);
		spinner.setOnItemSelectedListener(this);

		if (script.isEdgeTarget()) {
			spinner.setSelection(edgeOption.getName());
		} else if (script.getTargetName().isEmpty()) {
			spinner.setSelection(anyOption.getName());
		} else {
			spinner.setSelection(script.getTargetName());
		}

		return view;
	}

	@Override
	public void onNewOptionSelected(Integer spinnerId) {
	}

	@Override
	public void onEditOptionSelected(Integer spinnerId) {
	}

	@Override
	public void onStringOptionSelected(Integer spinnerId, String string) {
		if (edgeOption != null && string.equals(edgeOption.getName())) {
			script.setTargetName(WhenTouchesScript.EDGE_TARGET);
		} else {
			script.setTargetName(null);
		}
	}

	@Override
	public void onItemSelected(Integer spinnerId, @Nullable Sprite item) {
		script.setTargetName(item != null ? item.getName() : null);
	}

	@Override
	public Script getScript() {
		return script;
	}

	@Override
	public void addRequiredResources(final ResourcesSet requiredResourcesSet) {
		requiredResourcesSet.add(COLLISION);
	}

	@Override
	public void addActionToSequence(Sprite sprite, ScriptSequenceAction sequence) {
	}
}
