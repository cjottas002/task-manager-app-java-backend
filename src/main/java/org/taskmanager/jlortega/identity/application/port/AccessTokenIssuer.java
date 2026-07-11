package org.taskmanager.jlortega.identity.application.port;

import org.taskmanager.jlortega.identity.application.AccessToken;
import org.taskmanager.jlortega.identity.domain.UserAccount;

public interface AccessTokenIssuer {

	AccessToken issue(UserAccount user);
}
