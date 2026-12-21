-- Fictional demo squads. Edit roster rows to change the names used by the simulator.
CREATE TABLE match_players (
    match_id UUID NOT NULL REFERENCES matches(id) ON DELETE CASCADE,
    side VARCHAR(4) NOT NULL CHECK (side IN ('HOME', 'AWAY')),
    batting_order INTEGER NOT NULL CHECK (batting_order BETWEEN 1 AND 11),
    bowling_order INTEGER CHECK (bowling_order BETWEEN 1 AND 5),
    name VARCHAR(100) NOT NULL,
    PRIMARY KEY (match_id, side, batting_order),
    UNIQUE (match_id, side, bowling_order)
);

INSERT INTO match_players (match_id, side, batting_order, bowling_order, name)
SELECT m.id, squad.side, player.ordinality::int,
       CASE player.ordinality WHEN 8 THEN 1 WHEN 9 THEN 2 WHEN 10 THEN 3 WHEN 11 THEN 4 WHEN 6 THEN 5 END,
       player.name
FROM matches m
CROSS JOIN (VALUES
    ('HOME', ARRAY['Aarav Mehta','Vihaan Rao','Arjun Desai','Kabir Shah','Dev Malhotra','Ishaan Patel',
                   'Rohan Kapoor','Aditya Sethi','Neel Verma','Dhruv Nair','Varun Bhat']),
    ('AWAY', ARRAY['Ethan Walker','Liam Hughes','Noah Carter','Oliver Reid','Jack Bennett','Mason Clarke',
                   'Lucas Hayes','Henry Brooks','Finn Cooper','Oscar Mason','Leo Foster'])
) AS squad(side, names)
CROSS JOIN LATERAL unnest(squad.names) WITH ORDINALITY AS player(name, ordinality)
WHERE m.public_id = 'demo';

ALTER TABLE balls ADD COLUMN non_striker_name VARCHAR(100);

-- Replace only the simulator's former generated labels in demo history.
UPDATE balls b SET batsman_name = p.name
FROM matches m, match_players p
WHERE b.match_id = m.id AND p.match_id = m.id AND m.public_id = 'demo'
  AND p.side = CASE b.innings WHEN 1 THEN 'HOME' ELSE 'AWAY' END
  AND b.batsman_name = (CASE b.innings WHEN 1 THEN m.home_team ELSE m.away_team END) || ' batter ' || p.batting_order;
UPDATE balls b SET dismissed_player = p.name
FROM matches m, match_players p
WHERE b.match_id = m.id AND p.match_id = m.id AND m.public_id = 'demo'
  AND p.side = CASE b.innings WHEN 1 THEN 'HOME' ELSE 'AWAY' END
  AND b.dismissed_player = (CASE b.innings WHEN 1 THEN m.home_team ELSE m.away_team END) || ' batter ' || p.batting_order;
UPDATE balls b SET bowler_name = p.name
FROM matches m, match_players p
WHERE b.match_id = m.id AND p.match_id = m.id AND m.public_id = 'demo'
  AND p.side = CASE b.innings WHEN 1 THEN 'AWAY' ELSE 'HOME' END
  AND p.bowling_order IS NOT NULL
  AND b.bowler_name = (CASE b.innings WHEN 1 THEN m.away_team ELSE m.home_team END) || ' bowler ' || p.bowling_order;
