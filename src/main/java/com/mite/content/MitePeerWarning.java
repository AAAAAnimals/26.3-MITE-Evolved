package com.mite.content;

import java.util.List;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.animal.Animal;

/**
 * O-298（FS-AI-GRP-01）：canonical {@code og.warnPeersOfAttacker:1334-1353} 的端口实现。
 *
 * <pre>
 * warnPeersOfAttacker(peer_class, attacker):
 *   if (attacker == null) return
 *   peers = world.getEntitiesWithinAABB(peer_class, this.E.b(8.0, 4.0, 8.0))
 *   for (peer : peers)
 *      if ((!(peer instanceof oq) || !((oq)peer).bT())            // 未驯服
 *          && peer.getLastHarmingEntity() == null) {
 *         peer.setLastHarmingEntity(attacker)
 *         peer.considerFleeing()
 *         if (peer.has_decided_to_flee) {
 *            if (peer instanceof rp && ((rp)peer).bY()) ((rp)peer).setInLove(0)   // 逃跑则清 in-love
 *         } else {
 *            peer.setLastHarmingEntity(null)                        // 失败回滚
 *         }
 *      }
 * </pre>
 *
 * <p>调用点：canonical {@code rp:146-168}（{@code attackEntityFrom} 负面结果）⇒ 端口
 * {@code R196LivestockHurtWarnMixin}（{@code Animal.hurtServer} 返回 true）。
 *
 * <p><b>未游戏验证</b>。
 */
public final class MitePeerWarning {
	private MitePeerWarning() {
	}

	/**
	 * canonical {@code og.warnPeersOfAttacker(peer_class, nn attacker)}：攻击者域为 <b>{@code nn}（任意实体）</b>，
	 * 不是生物 —— {@code rp:155} 直接传 {@code damage.getResponsibleEntity()}，而 {@code nc:51-54} 返回任意
	 * {@code nn}（例如 TNT 爆炸源实体）。
	 */
	public static void warnPeersOfAttacker(Animal self, Class<? extends Animal> peerClass, Entity attacker) {
		if (attacker == null) {
			return;
		}

		List<? extends Animal> peers = self.level().getEntitiesOfClass(peerClass,
				self.getBoundingBox().inflate(8.0, 4.0, 8.0));

		for (Animal peer : peers) {
			// canonical `!(peer instanceof oq) || !((oq)peer).bT()`：已驯服的不示警
			if (peer instanceof TamableAnimal tame && tame.isTame()) {
				continue;
			}

			if (!(peer instanceof MiteLastHarming holder) || holder.mite$getLastHarmingEntity() != null) {
				continue;
			}

			holder.mite$setLastHarmingEntity(attacker);

			boolean decidedToFlee = peer instanceof MiteLivestock livestock && livestock.mite$considerFleeing();

			if (!decidedToFlee) {
				holder.mite$setLastHarmingEntity(null); // canonical :1347-1349 失败回滚
				continue;
			}

			if (peer.isInLove()) {
				peer.resetLove(); // canonical :1344-1346 `rp.bY() ⇒ setInLove(0)`
			}
		}
	}
}
