CREATE TABLE branch_git_info (
    id BIGINT NOT NULL AUTO_INCREMENT,
    branch_id BIGINT NOT NULL,
    git_commit VARCHAR(64) NOT NULL,
    created_date DATETIME,
    last_modified_date DATETIME,
    PRIMARY KEY (id)
);

ALTER TABLE branch_git_info
    ADD CONSTRAINT UK__BRANCH_GIT_INFO__BRANCH_ID UNIQUE (branch_id);

ALTER TABLE branch_git_info
    ADD CONSTRAINT FK__BRANCH_GIT_INFO__BRANCH_ID FOREIGN KEY (branch_id) REFERENCES branch (id);
