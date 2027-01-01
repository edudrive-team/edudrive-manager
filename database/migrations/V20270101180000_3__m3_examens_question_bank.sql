
-- ============================================================
-- EduDrive - Enrichissement de la banque des examens blancs
-- 40 questions supplémentaires
-- Thèmes : signalisation, priorités, circulation, dépassement,
-- stationnement, sécurité, météo et comportement du conducteur.
-- ============================================================

-- SIGNALISATION
INSERT INTO questions (theme, difficulty, statement, explanation, correct_index)
VALUES
('Signalisation', 1, 'Que signifie un panneau STOP ?', 'Le conducteur doit marquer un arrêt complet et céder le passage.', 1),
('Signalisation', 1, 'Que signale généralement un panneau triangulaire à bord rouge ?', 'Il annonce un danger.', 0),
('Signalisation', 2, 'Que signifie un panneau circulaire à bord rouge indiquant une limitation ?', 'Il indique une interdiction ou une limitation à respecter.', 2),
('Signalisation', 2, 'Que signifie un feu rouge fixe ?', 'Le conducteur doit s arrêter avant la ligne prévue.', 1),
('Signalisation', 3, 'Que doit faire un conducteur lorsqu un agent règle la circulation ?', 'Il doit respecter les indications de l agent.', 0);

-- PRIORITÉS
INSERT INTO questions (theme, difficulty, statement, explanation, correct_index)
VALUES
('Priorités', 1, 'À une intersection sans signalisation, quelle règle générale s applique ?', 'La priorité à droite s applique, sauf disposition particulière.', 0),
('Priorités', 1, 'Que faire devant un panneau cédez-le-passage ?', 'Laisser passer les usagers prioritaires avant de s engager.', 1),
('Priorités', 2, 'Un véhicule prioritaire approche avec ses avertisseurs spéciaux en fonctionnement. Que faire ?', 'Faciliter son passage sans créer de danger.', 2),
('Priorités', 2, 'En sortant d un chemin privé vers une route, qui doit céder le passage ?', 'Le conducteur qui rejoint la route doit céder le passage.', 0),
('Priorités', 3, 'Deux véhicules arrivent simultanément à une intersection sans signalisation. Quelle règle générale appliquer ?', 'La priorité à droite, sous réserve des règles particulières.', 1);

-- CIRCULATION
INSERT INTO questions (theme, difficulty, statement, explanation, correct_index)
VALUES
('Circulation', 1, 'Sur quelle partie de la chaussée circule normalement un véhicule au Maroc ?', 'La circulation s effectue normalement sur la voie de droite.', 0),
('Circulation', 1, 'Que faut-il faire avant de changer de voie ?', 'Contrôler son environnement, signaler son intention et vérifier la sécurité.', 2),
('Circulation', 2, 'Pourquoi faut-il adapter sa vitesse aux conditions de circulation ?', 'Pour conserver la maîtrise du véhicule et pouvoir réagir aux dangers.', 1),
('Circulation', 2, 'Que faire lorsque la circulation devient dense ?', 'Rester vigilant et conserver une distance de sécurité.', 0),
('Circulation', 3, 'Dans une voie réservée à une catégorie de véhicules, que doit faire un conducteur non autorisé ?', 'Ne pas utiliser cette voie.', 2);

-- DÉPASSEMENT
INSERT INTO questions (theme, difficulty, statement, explanation, correct_index)
VALUES
('Dépassement', 1, 'Quel côté utilise-t-on normalement pour dépasser ?', 'Le dépassement s effectue normalement par la gauche.', 1),
('Dépassement', 1, 'Que faut-il vérifier avant de dépasser ?', 'La visibilité, l absence de danger et la possibilité de terminer la manœuvre en sécurité.', 0),
('Dépassement', 2, 'Est-il prudent de dépasser à proximité d un virage sans visibilité ?', 'Non, car la visibilité est insuffisante.', 2),
('Dépassement', 2, 'Que doit faire le conducteur dépassé ?', 'Faciliter le dépassement sans accélérer ni gêner la manœuvre.', 1),
('Dépassement', 3, 'Pourquoi faut-il éviter un dépassement lorsque la distance disponible est insuffisante ?', 'Le rabattement pourrait devenir dangereux.', 0);

-- ARRÊT ET STATIONNEMENT
INSERT INTO questions (theme, difficulty, statement, explanation, correct_index)
VALUES
('Stationnement', 1, 'Quelle est la différence entre un arrêt et un stationnement ?', 'L arrêt est temporaire, tandis que le stationnement correspond à une immobilisation plus durable.', 2),
('Stationnement', 1, 'Peut-on stationner devant une sortie de garage ?', 'Non, cela peut empêcher l accès ou la sortie des véhicules.', 0),
('Stationnement', 2, 'Pourquoi faut-il éviter de stationner sur un passage piéton ?', 'Cela bloque le passage des piétons et réduit leur visibilité.', 1),
('Stationnement', 2, 'Avant de quitter un stationnement, que faut-il vérifier ?', 'La circulation autour du véhicule et la sécurité des autres usagers.', 2),
('Stationnement', 3, 'Que risque un véhicule stationné dans un endroit dangereux ou interdit ?', 'Il peut gêner la circulation et faire l objet d une sanction selon les règles applicables.', 0);

-- SÉCURITÉ ROUTIÈRE
INSERT INTO questions (theme, difficulty, statement, explanation, correct_index)
VALUES
('Sécurité', 1, 'Pourquoi la ceinture de sécurité est-elle importante ?', 'Elle réduit les risques de blessures en cas de collision.', 1),
('Sécurité', 1, 'Pourquoi faut-il respecter les distances de sécurité ?', 'Elles permettent de disposer du temps nécessaire pour réagir et freiner.', 0),
('Sécurité', 2, 'Que doit faire un conducteur à l approche d un passage piéton occupé ?', 'Ralentir et laisser traverser les piétons conformément aux règles.', 2),
('Sécurité', 2, 'Quel est le principal risque de l utilisation du téléphone au volant ?', 'Elle détourne l attention et réduit la capacité de réaction.', 1),
('Sécurité', 3, 'Pourquoi faut-il contrôler régulièrement l état des pneus ?', 'Des pneus en mauvais état peuvent compromettre l adhérence et le freinage.', 0);

-- CONDITIONS MÉTÉOROLOGIQUES
INSERT INTO questions (theme, difficulty, statement, explanation, correct_index)
VALUES
('Conditions météo', 1, 'Que faut-il faire lorsque la chaussée est mouillée ?', 'Réduire sa vitesse et augmenter la distance de sécurité.', 2),
('Conditions météo', 1, 'Quel éclairage utiliser lorsque la visibilité devient insuffisante ?', 'Utiliser les feux adaptés aux conditions de visibilité.', 1),
('Conditions météo', 2, 'Pourquoi faut-il être particulièrement prudent en cas de brouillard ?', 'La visibilité est réduite et les obstacles sont détectés plus tard.', 0),
('Conditions météo', 2, 'Comment réagir en cas de forte pluie ?', 'Ralentir progressivement et éviter les manœuvres brusques.', 2),
('Conditions météo', 3, 'Que faire si le véhicule perd de l adhérence sur une chaussée glissante ?', 'Éviter les réactions brusques et adapter progressivement sa conduite.', 1);

-- COMPORTEMENT DU CONDUCTEUR
INSERT INTO questions (theme, difficulty, statement, explanation, correct_index)
VALUES
('Conducteur', 1, 'Pourquoi faut-il régler son siège et ses rétroviseurs avant de démarrer ?', 'Pour assurer une bonne position de conduite et une visibilité suffisante.', 0),
('Conducteur', 1, 'Quel comportement adopter avant de démarrer ?', 'Vérifier que le véhicule et son environnement permettent un départ sûr.', 2),
('Conducteur', 2, 'Pourquoi la fatigue représente-t-elle un danger au volant ?', 'Elle diminue la vigilance et ralentit les réactions.', 1),
('Conducteur', 2, 'Que doit faire un conducteur qui ressent une forte fatigue ?', 'S arrêter dans un endroit sûr et se reposer avant de reprendre la route.', 0),
('Conducteur', 3, 'Quelle attitude adopter face à un comportement agressif d un autre conducteur ?', 'Garder son calme et éviter toute confrontation.', 2);

-- ============================================================
-- CHOIX DE RÉPONSES
-- Chaque question reçoit trois choix.
-- L ordre correspond à correct_index (index à partir de 0).
-- ============================================================

INSERT INTO question_choices (question_id, item_order, label)
SELECT q.id, c.item_order, c.label
FROM questions q
JOIN (
    VALUES
    ('Que signifie un panneau STOP ?', 0, 'Ralentir'),
    ('Que signifie un panneau STOP ?', 1, 'Marquer un arrêt complet et céder le passage'),
    ('Que signifie un panneau STOP ?', 2, 'Accélérer'),

    ('Que signale généralement un panneau triangulaire à bord rouge ?', 0, 'Un danger'),
    ('Que signale généralement un panneau triangulaire à bord rouge ?', 1, 'Une obligation'),
    ('Que signale généralement un panneau triangulaire à bord rouge ?', 2, 'Une indication touristique'),

    ('Que signifie un panneau circulaire à bord rouge indiquant une limitation ?', 0, 'Une indication de direction'),
    ('Que signifie un panneau circulaire à bord rouge indiquant une limitation ?', 1, 'Une information de service'),
    ('Que signifie un panneau circulaire à bord rouge indiquant une limitation ?', 2, 'Une interdiction ou une limitation'),

    ('Que signifie un feu rouge fixe ?', 0, 'Passer rapidement'),
    ('Que signifie un feu rouge fixe ?', 1, 'S arrêter'),
    ('Que signifie un feu rouge fixe ?', 2, 'Klaxonner'),

    ('Que doit faire un conducteur lorsqu un agent règle la circulation ?', 0, 'Suivre les indications de l agent'),
    ('Que doit faire un conducteur lorsqu un agent règle la circulation ?', 1, 'Suivre uniquement le feu'),
    ('Que doit faire un conducteur lorsqu un agent règle la circulation ?', 2, 'Suivre les autres véhicules'),

    ('À une intersection sans signalisation, quelle règle générale s applique ?', 0, 'La priorité à droite'),
    ('À une intersection sans signalisation, quelle règle générale s applique ?', 1, 'La priorité au véhicule le plus rapide'),
    ('À une intersection sans signalisation, quelle règle générale s applique ?', 2, 'La priorité au véhicule le plus grand'),

    ('Que faire devant un panneau cédez-le-passage ?', 0, 'Accélérer'),
    ('Que faire devant un panneau cédez-le-passage ?', 1, 'Céder le passage'),
    ('Que faire devant un panneau cédez-le-passage ?', 2, 'S arrêter obligatoirement dans tous les cas'),

    ('Un véhicule prioritaire approche avec ses avertisseurs spéciaux en fonctionnement. Que faire ?', 0, 'Accélérer'),
    ('Un véhicule prioritaire approche avec ses avertisseurs spéciaux en fonctionnement. Que faire ?', 1, 'Continuer sans changement'),
    ('Un véhicule prioritaire approche avec ses avertisseurs spéciaux en fonctionnement. Que faire ?', 2, 'Faciliter son passage sans danger'),

    ('En sortant d un chemin privé vers une route, qui doit céder le passage ?', 0, 'Le conducteur qui rejoint la route'),
    ('En sortant d un chemin privé vers une route, qui doit céder le passage ?', 1, 'Le véhicule déjà sur la route doit toujours s arrêter'),
    ('En sortant d un chemin privé vers une route, qui doit céder le passage ?', 2, 'Le véhicule le plus rapide'),

    ('Deux véhicules arrivent simultanément à une intersection sans signalisation. Quelle règle générale appliquer ?', 0, 'La priorité au véhicule le plus lourd'),
    ('Deux véhicules arrivent simultanément à une intersection sans signalisation. Quelle règle générale appliquer ?', 1, 'La priorité à droite'),
    ('Deux véhicules arrivent simultanément à une intersection sans signalisation. Quelle règle générale appliquer ?', 2, 'La priorité au véhicule le plus rapide'),

    ('Sur quelle partie de la chaussée circule normalement un véhicule au Maroc ?', 0, 'Sur la droite'),
    ('Sur quelle partie de la chaussée circule normalement un véhicule au Maroc ?', 1, 'Sur la gauche'),
    ('Sur quelle partie de la chaussée circule normalement un véhicule au Maroc ?', 2, 'Au milieu'),

    ('Que faut-il faire avant de changer de voie ?', 0, 'Changer immédiatement'),
    ('Que faut-il faire avant de changer de voie ?', 1, 'Klaxonner uniquement'),
    ('Que faut-il faire avant de changer de voie ?', 2, 'Contrôler, signaler et vérifier la sécurité'),

    ('Pourquoi faut-il adapter sa vitesse aux conditions de circulation ?', 0, 'Pour arriver plus vite'),
    ('Pourquoi faut-il adapter sa vitesse aux conditions de circulation ?', 1, 'Pour conserver la maîtrise du véhicule'),
    ('Pourquoi faut-il adapter sa vitesse aux conditions de circulation ?', 2, 'Pour éviter de regarder la route'),

    ('Que faire lorsque la circulation devient dense ?', 0, 'Rester vigilant et garder ses distances'),
    ('Que faire lorsque la circulation devient dense ?', 1, 'Suivre de très près le véhicule devant'),
    ('Que faire lorsque la circulation devient dense ?', 2, 'Changer constamment de voie'),

    ('Dans une voie réservée à une catégorie de véhicules, que doit faire un conducteur non autorisé ?', 0, 'L utiliser pour gagner du temps'),
    ('Dans une voie réservée à une catégorie de véhicules, que doit faire un conducteur non autorisé ?', 1, 'S y arrêter'),
    ('Dans une voie réservée à une catégorie de véhicules, que doit faire un conducteur non autorisé ?', 2, 'Ne pas l utiliser sans autorisation'),

    ('Quel côté utilise-t-on normalement pour dépasser ?', 0, 'Par la droite dans tous les cas'),
    ('Quel côté utilise-t-on normalement pour dépasser ?', 1, 'Normalement par la gauche'),
    ('Quel côté utilise-t-on normalement pour dépasser ?', 2, 'Par le côté le plus libre'),

    ('Que faut-il vérifier avant de dépasser ?', 0, 'La visibilité et la sécurité de la manœuvre'),
    ('Que faut-il vérifier avant de dépasser ?', 1, 'Uniquement la puissance du moteur'),
    ('Que faut-il vérifier avant de dépasser ?', 2, 'Uniquement la distance du véhicule dépassé'),

    ('Est-il prudent de dépasser à proximité d un virage sans visibilité ?', 0, 'Oui, en accélérant'),
    ('Est-il prudent de dépasser à proximité d un virage sans visibilité ?', 1, 'Oui, si le véhicule est puissant'),
    ('Est-il prudent de dépasser à proximité d un virage sans visibilité ?', 2, 'Non, faute de visibilité suffisante'),

    ('Que doit faire le conducteur dépassé ?', 0, 'Accélérer'),
    ('Que doit faire le conducteur dépassé ?', 1, 'Faciliter la manœuvre sans gêner'),
    ('Que doit faire le conducteur dépassé ?', 2, 'Se déporter vers le centre'),

    ('Pourquoi faut-il éviter un dépassement lorsque la distance disponible est insuffisante ?', 0, 'Le rabattement peut devenir dangereux'),
    ('Pourquoi faut-il éviter un dépassement lorsque la distance disponible est insuffisante ?', 1, 'Le dépassement sera toujours plus rapide'),
    ('Pourquoi faut-il éviter un dépassement lorsque la distance disponible est insuffisante ?', 2, 'Cela améliore la visibilité'),

    ('Quelle est la différence entre un arrêt et un stationnement ?', 0, 'Ils sont identiques'),
    ('Quelle est la différence entre un arrêt et un stationnement ?', 1, 'L arrêt est toujours plus long'),
    ('Quelle est la différence entre un arrêt et un stationnement ?', 2, 'L arrêt est temporaire, le stationnement plus durable'),

    ('Peut-on stationner devant une sortie de garage ?', 0, 'Non'),
    ('Peut-on stationner devant une sortie de garage ?', 1, 'Oui, si les feux sont allumés'),
    ('Peut-on stationner devant une sortie de garage ?', 2, 'Oui, pour quelques minutes dans tous les cas'),

    ('Pourquoi faut-il éviter de stationner sur un passage piéton ?', 0, 'Pour faciliter le dépassement'),
    ('Pourquoi faut-il éviter de stationner sur un passage piéton ?', 1, 'Pour préserver le passage et la visibilité des piétons'),
    ('Pourquoi faut-il éviter de stationner sur un passage piéton ?', 2, 'Pour éviter les embouteillages uniquement'),

    ('Avant de quitter un stationnement, que faut-il vérifier ?', 0, 'Regarder uniquement devant'),
    ('Avant de quitter un stationnement, que faut-il vérifier ?', 1, 'Klaxonner'),
    ('Avant de quitter un stationnement, que faut-il vérifier ?', 2, 'Vérifier la circulation et la sécurité autour du véhicule'),

    ('Que risque un véhicule stationné dans un endroit dangereux ou interdit ?', 0, 'Une gêne et une sanction possible'),
    ('Que risque un véhicule stationné dans un endroit dangereux ou interdit ?', 1, 'Une priorité automatique'),
    ('Que risque un véhicule stationné dans un endroit dangereux ou interdit ?', 2, 'Aucun risque'),

    ('Pourquoi la ceinture de sécurité est-elle importante ?', 0, 'Elle augmente la vitesse'),
    ('Pourquoi la ceinture de sécurité est-elle importante ?', 1, 'Elle réduit les risques de blessures'),
    ('Pourquoi la ceinture de sécurité est-elle importante ?', 2, 'Elle remplace les airbags'),

    ('Pourquoi faut-il respecter les distances de sécurité ?', 0, 'Elles donnent du temps pour réagir et freiner'),
    ('Pourquoi faut-il respecter les distances de sécurité ?', 1, 'Elles permettent de dépasser plus vite'),
    ('Pourquoi faut-il respecter les distances de sécurité ?', 2, 'Elles évitent de regarder les rétroviseurs'),

    ('Que doit faire un conducteur à l approche d un passage piéton occupé ?', 0, 'Accélérer'),
    ('Que doit faire un conducteur à l approche d un passage piéton occupé ?', 1, 'Klaxonner pour faire partir les piétons'),
    ('Que doit faire un conducteur à l approche d un passage piéton occupé ?', 2, 'Ralentir et laisser traverser conformément aux règles'),

    ('Quel est le principal risque de l utilisation du téléphone au volant ?', 0, 'Elle améliore la concentration'),
    ('Quel est le principal risque de l utilisation du téléphone au volant ?', 1, 'Elle détourne l attention'),
    ('Quel est le principal risque de l utilisation du téléphone au volant ?', 2, 'Elle améliore les réflexes'),

    ('Pourquoi faut-il contrôler régulièrement l état des pneus ?', 0, 'Ils influencent l adhérence et le freinage'),
    ('Pourquoi faut-il contrôler régulièrement l état des pneus ?', 1, 'Ils changent uniquement le confort'),
    ('Pourquoi faut-il contrôler régulièrement l état des pneus ?', 2, 'Ils n ont aucun effet'),

    ('Que faut-il faire lorsque la chaussée est mouillée ?', 0, 'Accélérer'),
    ('Que faut-il faire lorsque la chaussée est mouillée ?', 1, 'Freiner brutalement'),
    ('Que faut-il faire lorsque la chaussée est mouillée ?', 2, 'Ralentir et augmenter les distances'),

    ('Quel éclairage utiliser lorsque la visibilité devient insuffisante ?', 0, 'Éteindre tous les feux'),
    ('Quel éclairage utiliser lorsque la visibilité devient insuffisante ?', 1, 'Utiliser les feux adaptés'),
    ('Quel éclairage utiliser lorsque la visibilité devient insuffisante ?', 2, 'Utiliser uniquement les feux de détresse'),

    ('Pourquoi faut-il être particulièrement prudent en cas de brouillard ?', 0, 'La visibilité réduite retarde la détection des dangers'),
    ('Pourquoi faut-il être particulièrement prudent en cas de brouillard ?', 1, 'La route devient toujours plus large'),
    ('Pourquoi faut-il être particulièrement prudent en cas de brouillard ?', 2, 'Le freinage devient inutile'),

    ('Comment réagir en cas de forte pluie ?', 0, 'Accélérer'),
    ('Comment réagir en cas de forte pluie ?', 1, 'Freiner brusquement'),
    ('Comment réagir en cas de forte pluie ?', 2, 'Ralentir et éviter les gestes brusques'),

    ('Que faire si le véhicule perd de l adhérence sur une chaussée glissante ?', 0, 'Tourner brusquement'),
    ('Que faire si le véhicule perd de l adhérence sur une chaussée glissante ?', 1, 'Éviter les réactions brusques'),
    ('Que faire si le véhicule perd de l adhérence sur une chaussée glissante ?', 2, 'Accélérer fortement'),

    ('Pourquoi faut-il régler son siège et ses rétroviseurs avant de démarrer ?', 0, 'Pour assurer une bonne position et une bonne visibilité'),
    ('Pourquoi faut-il régler son siège et ses rétroviseurs avant de démarrer ?', 1, 'Pour augmenter la vitesse'),
    ('Pourquoi faut-il régler son siège et ses rétroviseurs avant de démarrer ?', 2, 'Pour économiser du carburant uniquement'),

    ('Quel comportement adopter avant de démarrer ?', 0, 'Démarrer sans regarder'),
    ('Quel comportement adopter avant de démarrer ?', 1, 'Klaxonner systématiquement'),
    ('Quel comportement adopter avant de démarrer ?', 2, 'Vérifier que le départ peut se faire en sécurité'),

    ('Pourquoi la fatigue représente-t-elle un danger au volant ?', 0, 'Elle améliore la vigilance'),
    ('Pourquoi la fatigue représente-t-elle un danger au volant ?', 1, 'Elle réduit la vigilance et ralentit les réactions'),
    ('Pourquoi la fatigue représente-t-elle un danger au volant ?', 2, 'Elle n a aucun effet'),

    ('Que doit faire un conducteur qui ressent une forte fatigue ?', 0, 'S arrêter dans un endroit sûr et se reposer'),
    ('Que doit faire un conducteur qui ressent une forte fatigue ?', 1, 'Augmenter la vitesse'),
    ('Que doit faire un conducteur qui ressent une forte fatigue ?', 2, 'Ouvrir la fenêtre et continuer sans pause'),

    ('Quelle attitude adopter face à un comportement agressif d un autre conducteur ?', 0, 'Répondre agressivement'),
    ('Quelle attitude adopter face à un comportement agressif d un autre conducteur ?', 1, 'Bloquer l autre conducteur'),
    ('Quelle attitude adopter face à un comportement agressif d un autre conducteur ?', 2, 'Garder son calme et éviter la confrontation')
) AS c(statement, item_order, label)
    ON TRUE
WHERE q.statement = c.statement
  AND q.id > 2;
