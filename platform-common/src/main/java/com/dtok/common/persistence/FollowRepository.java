package com.dtok.common.persistence;

import com.datastax.oss.driver.api.core.CqlSession;
import com.datastax.oss.driver.api.core.cql.PreparedStatement;
import com.datastax.oss.driver.api.core.cql.Row;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.LinkedHashSet;
import java.util.Set;

@Repository
public class FollowRepository {

    private final CqlSession session;
    private final PreparedStatement findFollow;
    private final PreparedStatement insertFollowByUser;
    private final PreparedStatement insertFollowerByCreator;
    private final PreparedStatement deleteFollowByUser;
    private final PreparedStatement deleteFollowerByCreator;
    private final PreparedStatement findCreatorsByUser;
    private final PreparedStatement findFollowersByCreator;

    public FollowRepository(CqlSession session) {
        this.session = session;
        this.findFollow = session.prepare("SELECT creator_id FROM follows_by_user WHERE user_id = ? AND creator_id = ?");
        this.insertFollowByUser = session.prepare("INSERT INTO follows_by_user (user_id, creator_id, created_at) VALUES (?, ?, ?)");
        this.insertFollowerByCreator = session.prepare("INSERT INTO followers_by_creator (creator_id, user_id, created_at) VALUES (?, ?, ?)");
        this.deleteFollowByUser = session.prepare("DELETE FROM follows_by_user WHERE user_id = ? AND creator_id = ?");
        this.deleteFollowerByCreator = session.prepare("DELETE FROM followers_by_creator WHERE creator_id = ? AND user_id = ?");
        this.findCreatorsByUser = session.prepare("SELECT creator_id FROM follows_by_user WHERE user_id = ?");
        this.findFollowersByCreator = session.prepare("SELECT user_id FROM followers_by_creator WHERE creator_id = ?");
    }

    public boolean follow(String userId, String creatorId, Instant createdAt) {
        Row existing = session.execute(findFollow.bind(userId, creatorId)).one();
        if (existing != null) {
            return false;
        }
        session.execute(insertFollowByUser.bind(userId, creatorId, createdAt));
        session.execute(insertFollowerByCreator.bind(creatorId, userId, createdAt));
        return true;
    }

    public boolean unfollow(String userId, String creatorId) {
        Row existing = session.execute(findFollow.bind(userId, creatorId)).one();
        if (existing == null) {
            return false;
        }
        session.execute(deleteFollowByUser.bind(userId, creatorId));
        session.execute(deleteFollowerByCreator.bind(creatorId, userId));
        return true;
    }

    public Set<String> findCreatorsByUser(String userId) {
        Set<String> creatorIds = new LinkedHashSet<>();
        for (Row row : session.execute(findCreatorsByUser.bind(userId))) {
            creatorIds.add(row.getString("creator_id"));
        }
        return creatorIds;
    }

    public Set<String> findFollowersByCreator(String creatorId) {
        Set<String> followerIds = new LinkedHashSet<>();
        for (Row row : session.execute(findFollowersByCreator.bind(creatorId))) {
            followerIds.add(row.getString("user_id"));
        }
        return followerIds;
    }
}
