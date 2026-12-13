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

import android.os.SystemClock;

import org.catrobat.catroid.ProjectManager;
import org.catrobat.catroid.content.eventids.WhenTouchesEventId;
import org.catrobat.catroid.formulaeditor.common.FormulaElementOperations;
import org.catrobat.catroid.sensing.CollisionDetection;
import org.catrobat.catroid.stage.StageActivity;
import org.catrobat.catroid.stage.StageListener;

/**
 * Dispara el evento "Cuando toque" una sola vez cada vez que el objeto EMPIEZA a tocar
 * a otro objeto (o el borde). Mientras siga tocando no se repite; hay que separarse
 * y volver a tocar para que se dispare otra vez.
 */
public class WhenTouchesTrigger {

	// Tiempo de espera al iniciar la escena, para que los polígonos de colisión ya estén listos.
	private static final long START_DELAY_MS = 200;

	private final String targetName;
	private boolean wasTouching = false;
	private boolean ready = false;
	private long startTime = 0;

	WhenTouchesTrigger(String targetName) {
		this.targetName = targetName == null ? "" : targetName;
	}

	void evaluateAndTriggerActions(Sprite sprite) {
		StageListener stageListener = StageActivity.stageListener;
		if (stageListener == null || !stageListener.firstFrameDrawn) {
			return;
		}

		if (!ready) {
			long now = SystemClock.uptimeMillis();
			if (startTime == 0) {
				startTime = now;
				return;
			}
			if (now - startTime < START_DELAY_MS) {
				return;
			}
			ready = true;
		}

		boolean touching = isTouching(sprite, stageListener);
		if (touching && !wasTouching) {
			sprite.look.fire(new EventWrapper(new WhenTouchesEventId(targetName), false));
		}
		wasTouching = touching;
	}

	void reset() {
		wasTouching = false;
		ready = false;
		startTime = 0;
	}

	private boolean isTouching(Sprite sprite, StageListener stageListener) {
		Scene scene = ProjectManager.getInstance().getCurrentlyPlayingScene();
		if (scene == null) {
			return false;
		}

		if (WhenTouchesScript.EDGE_TARGET.equals(targetName)) {
			return touchesEdge(sprite);
		}
		if (targetName.isEmpty()) {
			return touchesAnyObject(sprite, scene, stageListener);
		}
		return FormulaElementOperations.tryInterpretCollision(sprite.look, targetName, scene,
				stageListener) > 0;
	}

	private boolean touchesEdge(Sprite sprite) {
		Project project = ProjectManager.getInstance().getCurrentProject();
		if (project == null || !sprite.look.isVisible() || !sprite.look.isLookVisible()) {
			return false;
		}
		return CollisionDetection.collidesWithEdge(sprite.look.getCurrentCollisionPolygon(),
				project.getScreenRectangle());
	}

	private boolean touchesAnyObject(Sprite sprite, Scene scene, StageListener stageListener) {
		// El objeto original y sus clones no cuentan entre sí, y el fondo tampoco.
		Sprite family = sprite.myOriginal != null ? sprite.myOriginal : sprite;

		for (Sprite candidate : scene.getSpriteList()) {
			if (candidate == family || candidate.isBackgroundSprite()) {
				continue;
			}
			for (Sprite other : FormulaElementOperations.getAllClones(candidate, stageListener)) {
				if (other.look != null
						&& CollisionDetection.checkCollisionBetweenLooks(sprite.look, other.look)) {
					return true;
				}
			}
		}
		return false;
	}
}
