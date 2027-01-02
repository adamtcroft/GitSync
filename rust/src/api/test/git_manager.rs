// use std::env;
// use std::fs;
// use std::path::{Path, PathBuf};
// use std::process::Command;
// use std::sync::Arc;
// use std::time::Duration;

// use futures::executor::block_on;
// use tempfile::TempDir;
// use tokio::sync::Mutex;
// use tokio::time;
// use dotenv::dotenv;

// // Configuration struct to hold all environment variables
// pub struct Config {
//     pub git_user_name: String,
//     pub git_user_email: String,
//     pub remote_name: String,
//     pub remote_auth_type: String,
//     pub git_username: String,
//     pub git_password: String,
//     pub temp_dir_prefix: String,
//     pub local_repo_path: Option<String>,
//     pub origin_repo_path: Option<String>,
//     pub clone_repo_path: Option<String>,
// }

// impl Config {
//     // Create a new Config instance by loading values from environment variables
//     pub fn new() -> Self {
//         // Load environment variables from .env file
//         dotenv().ok();
        
//         Config {
//             git_user_name: env::var("GIT_USER_NAME").unwrap_or_else(|_| "Test User".to_string()),
//             git_user_email: env::var("GIT_USER_EMAIL").unwrap_or_else(|_| "test@example.com".to_string()),
//             remote_name: env::var("REMOTE_NAME").unwrap_or_else(|_| "origin".to_string()),
//             remote_auth_type: env::var("REMOTE_AUTH_TYPE").unwrap_or_else(|_| "HTTPS".to_string()),
//             git_username: env::var("GIT_USERNAME").unwrap_or_default(),
//             git_password: env::var("GIT_PASSWORD").unwrap_or_default(),
//             temp_dir_prefix: env::var("TEMP_DIR_PREFIX").unwrap_or_else(|_| "git_test_".to_string()),
//             local_repo_path: env::var("LOCAL_REPO_PATH").ok(),
//             origin_repo_path: env::var("ORIGIN_REPO_PATH").ok(),
//             clone_repo_path: env::var("CLONE_REPO_PATH").ok(),
//         }
//     }
    
//     // Get user credentials as a tuple
//     pub fn get_credentials(&self) -> (String, String) {
//         (self.git_username.clone(), self.git_password.clone())
//     }
    
//     // Get git user info as a tuple
//     pub fn get_user_info(&self) -> (String, String) {
//         (self.git_user_name.clone(), self.git_user_email.clone())
//     }
// }


// // Mock implementation for DartFnFuture
// struct DartFnFuture;

// impl DartFnFuture {
//     fn new() -> Self {
//         DartFnFuture {}
//     }
// }

// // Mock callback functions
// async fn mock_callback() {}
// async fn mock_log(_log_type: crate::LogType, _message: String) {}

// // Helper function to setup test repositories
// fn setup_test_repos() -> (PathBuf, PathBuf, TempDir) {
//     // Load configuration
//     let config = Config::new();
    
//     // Create a temporary directory for our test repositories
//     let temp_dir = tempfile::tempdir().unwrap();
    
//     // Use configured paths or generate new ones
//     let origin_path = match config.origin_repo_path {
//         Some(path) => PathBuf::from(path),
//         None => temp_dir.path().join("origin"),
//     };
    
//     let local_path = match config.local_repo_path {
//         Some(path) => PathBuf::from(path),
//         None => temp_dir.path().join("local"),
//     };
    
//     let clone_path = match config.clone_repo_path {
//         Some(path) => PathBuf::from(path),
//         None => temp_dir.path().join("clone"),
//     };
    
//     // Create directories
//     fs::create_dir_all(&origin_path).unwrap();
//     fs::create_dir_all(&local_path).unwrap();
    
//     // Initialize origin as a bare repository
//     Command::new("git")
//         .args(&["init", "--bare"])
//         .current_dir(&origin_path)
//         .output()
//         .expect("Failed to initialize origin repo");
    
//     // Initialize local repo
//     Command::new("git")
//         .args(&["init"])
//         .current_dir(&local_path)
//         .output()
//         .expect("Failed to initialize local repo");
    
//     // Configure git user
//     Command::new("git")
//         .args(&["config", "user.name", &config.git_user_name])
//         .current_dir(&local_path)
//         .output()
//         .expect("Failed to configure git user name");
    
//     Command::new("git")
//         .args(&["config", "user.email", &config.git_user_email])
//         .current_dir(&local_path)
//         .output()
//         .expect("Failed to configure git user email");
    
//     // Add origin as remote
//     Command::new("git")
//         .args(&["remote", "add", &config.remote_name, origin_path.to_str().unwrap()])
//         .current_dir(&local_path)
//         .output()
//         .expect("Failed to add remote");
    
//     // Create and commit an initial file
//     fs::write(local_path.join("initial.txt"), "Initial content").unwrap();
    
//     Command::new("git")
//         .args(&["add", "initial.txt"])
//         .current_dir(&local_path)
//         .output()
//         .expect("Failed to add initial file");
    
//     Command::new("git")
//         .args(&["commit", "-m", "Initial commit"])
//         .current_dir(&local_path)
//         .output()
//         .expect("Failed to commit initial file");
    
//     // Push to origin
//     Command::new("git")
//         .args(&["push", "-u", &config.remote_name, "main"])
//         .current_dir(&local_path)
//         .output()
//         .expect("Failed to push initial commit");
    
//     // Clone from origin
//     Command::new("git")
//         .args(&["clone", origin_path.to_str().unwrap(), clone_path.to_str().unwrap()])
//         .output()
//         .expect("Failed to clone repository");
    
//     // Configure git user in clone
//     Command::new("git")
//         .args(&["config", "user.name", &config.git_user_name])
//         .current_dir(&clone_path)
//         .output()
//         .expect("Failed to configure git user name in clone");
    
//     Command::new("git")
//         .args(&["config", "user.email", &config.git_user_email])
//         .current_dir(&clone_path)
//         .output()
//         .expect("Failed to configure git user email in clone");
    
//     (local_path, clone_path, temp_dir)
// }

// #[cfg(test)]
// mod tests {
//     use super::*;
//     use std::thread;
    
//     use crate::{
//         clone_repository, download_changes, force_pull, force_push, get_branch_name,
//         get_conflicting, get_uncommitted_file_paths, upload_changes, LogType,
//     };

//     #[test]
//     fn test_sync_push_changes_file_edit() {
//         let (local_path, clone_path, _temp_dir) = setup_test_repos();
        
//         // Edit a file in local repo
//         fs::write(local_path.join("initial.txt"), "Modified content").unwrap();
        
//         // Push changes
//         let result = block_on(upload_changes(
//             local_path.to_str().unwrap().to_string(),
//             "origin".to_string(),
//             "HTTPS".to_string(),
//             ("".to_string(), "".to_string()),
//             ("Test User".to_string(), "test@example.com".to_string()),
//             mock_callback,
//             mock_callback,
//             None,
//             "Modified initial file".to_string(),
//             mock_log,
//         ));
        
//         assert!(result.is_ok());
//         assert_eq!(result.unwrap(), Some(true));
        
//         // Pull in clone to verify changes were pushed
//         Command::new("git")
//             .args(&["pull"])
//             .current_dir(&clone_path)
//             .output()
//             .expect("Failed to pull changes");
        
//         // Verify file was modified in clone
//         let content = fs::read_to_string(clone_path.join("initial.txt")).unwrap();
//         assert_eq!(content, "Modified content");
//     }
    
//     #[test]
//     fn test_sync_push_changes_file_create() {
//         let (local_path, clone_path, _temp_dir) = setup_test_repos();
        
//         // Create a new file in local repo
//         fs::write(local_path.join("new_file.txt"), "New file content").unwrap();
        
//         // Push changes
//         let result = block_on(upload_changes(
//             local_path.to_str().unwrap().to_string(),
//             "origin".to_string(),
//             "HTTPS".to_string(),
//             ("".to_string(), "".to_string()),
//             ("Test User".to_string(), "test@example.com".to_string()),
//             mock_callback,
//             mock_callback,
//             None,
//             "Added new file".to_string(),
//             mock_log,
//         ));
        
//         assert!(result.is_ok());
//         assert_eq!(result.unwrap(), Some(true));
        
//         // Pull in clone to verify changes were pushed
//         Command::new("git")
//             .args(&["pull"])
//             .current_dir(&clone_path)
//             .output()
//             .expect("Failed to pull changes");
        
//         // Verify new file exists in clone
//         assert!(clone_path.join("new_file.txt").exists());
//         let content = fs::read_to_string(clone_path.join("new_file.txt")).unwrap();
//         assert_eq!(content, "New file content");
//     }
    
//     #[test]
//     fn test_sync_push_changes_file_delete() {
//         let (local_path, clone_path, _temp_dir) = setup_test_repos();
        
//         // Delete file in local repo
//         fs::remove_file(local_path.join("initial.txt")).unwrap();
        
//         // Push changes
//         let result = block_on(upload_changes(
//             local_path.to_str().unwrap().to_string(),
//             "origin".to_string(),
//             "HTTPS".to_string(),
//             ("".to_string(), "".to_string()),
//             ("Test User".to_string(), "test@example.com".to_string()),
//             mock_callback,
//             mock_callback,
//             None,
//             "Deleted initial file".to_string(),
//             mock_log,
//         ));
        
//         assert!(result.is_ok());
//         assert_eq!(result.unwrap(), Some(true));
        
//         // Pull in clone to verify changes were pushed
//         Command::new("git")
//             .args(&["pull"])
//             .current_dir(&clone_path)
//             .output()
//             .expect("Failed to pull changes");
        
//         // Verify file was deleted in clone
//         assert!(!clone_path.join("initial.txt").exists());
//     }
    
//     #[test]
//     fn test_sync_push_changes_folder_create() {
//         let (local_path, clone_path, _temp_dir) = setup_test_repos();
        
//         // Create a new folder and file in local repo
//         fs::create_dir_all(local_path.join("new_folder")).unwrap();
//         fs::write(local_path.join("new_folder/file.txt"), "File in new folder").unwrap();
        
//         // Push changes
//         let result = block_on(upload_changes(
//             local_path.to_str().unwrap().to_string(),
//             "origin".to_string(),
//             "HTTPS".to_string(),
//             ("".to_string(), "".to_string()),
//             ("Test User".to_string(), "test@example.com".to_string()),
//             mock_callback,
//             mock_callback,
//             None,
//             "Added new folder with file".to_string(),
//             mock_log,
//         ));
        
//         assert!(result.is_ok());
//         assert_eq!(result.unwrap(), Some(true));
        
//         // Pull in clone to verify changes were pushed
//         Command::new("git")
//             .args(&["pull"])
//             .current_dir(&clone_path)
//             .output()
//             .expect("Failed to pull changes");
        
//         // Verify folder and file exist in clone
//         assert!(clone_path.join("new_folder").exists());
//         assert!(clone_path.join("new_folder/file.txt").exists());
//         let content = fs::read_to_string(clone_path.join("new_folder/file.txt")).unwrap();
//         assert_eq!(content, "File in new folder");
//     }
    
//     #[test]
//     fn test_sync_push_changes_folder_delete() {
//         let (local_path, clone_path, _temp_dir) = setup_test_repos();
        
//         // Create a folder and file first
//         fs::create_dir_all(local_path.join("folder_to_delete")).unwrap();
//         fs::write(local_path.join("folder_to_delete/file.txt"), "File to delete").unwrap();
        
//         // Commit it
//         Command::new("git")
//             .args(&["add", "."])
//             .current_dir(&local_path)
//             .output()
//             .expect("Failed to add folder");
        
//         Command::new("git")
//             .args(&["commit", "-m", "Add folder to delete"])
//             .current_dir(&local_path)
//             .output()
//             .expect("Failed to commit folder");
        
//         Command::new("git")
//             .args(&["push"])
//             .current_dir(&local_path)
//             .output()
//             .expect("Failed to push folder");
        
//         // Pull in clone to get folder
//         Command::new("git")
//             .args(&["pull"])
//             .current_dir(&clone_path)
//             .output()
//             .expect("Failed to pull folder");
        
//         // Now delete the folder
//         if cfg!(windows) {
//             fs::remove_file(local_path.join("folder_to_delete/file.txt")).unwrap();
//             fs::remove_dir(local_path.join("folder_to_delete")).unwrap();
//         } else {
//             fs::remove_dir_all(local_path.join("folder_to_delete")).unwrap();
//         }
        
//         // Push changes
//         let result = block_on(upload_changes(
//             local_path.to_str().unwrap().to_string(),
//             "origin".to_string(),
//             "HTTPS".to_string(),
//             ("".to_string(), "".to_string()),
//             ("Test User".to_string(), "test@example.com".to_string()),
//             mock_callback,
//             mock_callback,
//             None,
//             "Deleted folder".to_string(),
//             mock_log,
//         ));
        
//         assert!(result.is_ok());
//         assert_eq!(result.unwrap(), Some(true));
        
//         // Pull in clone to verify changes were pushed
//         Command::new("git")
//             .args(&["pull"])
//             .current_dir(&clone_path)
//             .output()
//             .expect("Failed to pull changes");
        
//         // Verify folder was deleted in clone
//         assert!(!clone_path.join("folder_to_delete").exists());
//     }
    
//     #[test]
//     fn test_sync_pull_changes() {
//         let (local_path, clone_path, _temp_dir) = setup_test_repos();
        
//         // Make changes in clone repo
//         fs::write(clone_path.join("clone_file.txt"), "Content from clone").unwrap();
        
//         // Commit and push from clone
//         Command::new("git")
//             .args(&["add", "clone_file.txt"])
//             .current_dir(&clone_path)
//             .output()
//             .expect("Failed to add file in clone");
        
//         Command::new("git")
//             .args(&["commit", "-m", "Added file from clone"])
//             .current_dir(&clone_path)
//             .output()
//             .expect("Failed to commit file in clone");
        
//         Command::new("git")
//             .args(&["push"])
//             .current_dir(&clone_path)
//             .output()
//             .expect("Failed to push from clone");
        
//         // Pull changes in local
//         let result = block_on(download_changes(
//             &local_path.to_str().unwrap().to_string(),
//             &"origin".to_string(),
//             &"HTTPS".to_string(),
//             &("".to_string(), "".to_string()),
//             &("Test User".to_string(), "test@example.com".to_string()),
//             mock_callback,
//             mock_log,
//         ));
        
//         assert!(result.is_ok());
//         assert_eq!(result.unwrap(), Some(true));
        
//         // Verify file exists in local
//         assert!(local_path.join("clone_file.txt").exists());
//         let content = fs::read_to_string(local_path.join("clone_file.txt")).unwrap();
//         assert_eq!(content, "Content from clone");
//     }
    
//     #[test]
//     fn test_cause_merge_conflict() {
//         let (local_path, clone_path, _temp_dir) = setup_test_repos();
        
//         // Edit the same file with different content in both repos
//         fs::write(local_path.join("initial.txt"), "Local change").unwrap();
//         fs::write(clone_path.join("initial.txt"), "Clone change").unwrap();
        
//         // Commit and push from clone first
//         Command::new("git")
//             .args(&["add", "initial.txt"])
//             .current_dir(&clone_path)
//             .output()
//             .expect("Failed to add file in clone");
        
//         Command::new("git")
//             .args(&["commit", "-m", "Changed file in clone"])
//             .current_dir(&clone_path)
//             .output()
//             .expect("Failed to commit file in clone");
        
//         Command::new("git")
//             .args(&["push"])
//             .current_dir(&clone_path)
//             .output()
//             .expect("Failed to push from clone");
        
//         // Now try to push from local, it should detect a merge conflict
//         let result = block_on(upload_changes(
//             local_path.to_str().unwrap().to_string(),
//             "origin".to_string(),
//             "HTTPS".to_string(),
//             ("".to_string(), "".to_string()),
//             ("Test User".to_string(), "test@example.com".to_string()),
//             mock_callback,
//             mock_callback,
//             None,
//             "Changed file locally".to_string(),
//             mock_log,
//         ));
        
//         // Should fail or indicate there's a conflict
//         assert!(result.is_ok());
//         // This can either return Some(false) or indicate a merge conflict
        
//         // Check for conflicting files
//         let conflicts = block_on(get_conflicting(
//             &local_path.to_str().unwrap().to_string(),
//             mock_log,
//         ));
        
//         // There should be conflicts in initial.txt
//         assert!(conflicts.contains(&"initial.txt".to_string()) || 
//                 conflicts.iter().any(|path| path.contains("initial.txt")));
//     }
    
//     #[test]
//     fn test_force_pull_to_resolve_conflict() {
//         let (local_path, clone_path, _temp_dir) = setup_test_repos();
        
//         // Edit the same file with different content in both repos
//         fs::write(local_path.join("initial.txt"), "Local change").unwrap();
//         fs::write(clone_path.join("initial.txt"), "Clone change").unwrap();
        
//         // Commit and push from clone first
//         Command::new("git")
//             .args(&["add", "initial.txt"])
//             .current_dir(&clone_path)
//             .output()
//             .expect("Failed to add file in clone");
        
//         Command::new("git")
//             .args(&["commit", "-m", "Changed file in clone"])
//             .current_dir(&clone_path)
//             .output()
//             .expect("Failed to commit file in clone");
        
//         Command::new("git")
//             .args(&["push"])
//             .current_dir(&clone_path)
//             .output()
//             .expect("Failed to push from clone");
        
//         // Now do a force pull from local to resolve conflict
//         let result = block_on(force_pull(
//             local_path.to_str().unwrap().to_string(),
//             "origin".to_string(),
//             "HTTPS".to_string(),
//             ("".to_string(), "".to_string()),
//             ("Test User".to_string(), "test@example.com".to_string()),
//             mock_log,
//         ));
        
//         assert!(result.is_ok());
        
//         // Verify local file now has clone content
//         let content = fs::read_to_string(local_path.join("initial.txt")).unwrap();
//         assert_eq!(content, "Clone change");
//     }
    
//     #[test]
//     fn test_force_push_to_resolve_conflict() {
//         let (local_path, clone_path, _temp_dir) = setup_test_repos();
        
//         // Edit the same file with different content in both repos
//         fs::write(local_path.join("initial.txt"), "Local change that will win").unwrap();
//         fs::write(clone_path.join("initial.txt"), "Clone change that will lose").unwrap();
        
//         // Commit and push from clone first
//         Command::new("git")
//             .args(&["add", "initial.txt"])
//             .current_dir(&clone_path)
//             .output()
//             .expect("Failed to add file in clone");
        
//         Command::new("git")
//             .args(&["commit", "-m", "Changed file in clone"])
//             .current_dir(&clone_path)
//             .output()
//             .expect("Failed to commit file in clone");
        
//         Command::new("git")
//             .args(&["push"])
//             .current_dir(&clone_path)
//             .output()
//             .expect("Failed to push from clone");
        
//         // Now do a force push from local to override remote
//         let result = block_on(force_push(
//             local_path.to_str().unwrap().to_string(),
//             "origin".to_string(),
//             "HTTPS".to_string(),
//             ("".to_string(), "".to_string()),
//             ("Test User".to_string(), "test@example.com".to_string()),
//             "Force push to override remote".to_string(),
//             mock_log,
//         ));
        
//         assert!(result.is_ok());
        
//         // Pull in clone to verify changes were overwritten
//         Command::new("git")
//             .args(&["fetch", "--all"])
//             .current_dir(&clone_path)
//             .output()
//             .expect("Failed to fetch changes");
        
//         Command::new("git")
//             .args(&["reset", "--hard", "origin/main"])
//             .current_dir(&clone_path)
//             .output()
//             .expect("Failed to reset to origin/main");
        
//         // Verify clone file now has local content
//         let content = fs::read_to_string(clone_path.join("initial.txt")).unwrap();
//         assert_eq!(content, "Local change that will win");
//     }
    
//     #[test]
//     fn test_manual_sync() {
//         let (local_path, clone_path, _temp_dir) = setup_test_repos();
        
//         // Add a file with specific path in local repo
//         fs::write(local_path.join("manual_sync.txt"), "Manual sync content").unwrap();
        
//         // Push changes with specific file path
//         let result = block_on(upload_changes(
//             local_path.to_str().unwrap().to_string(),
//             "origin".to_string(),
//             "HTTPS".to_string(),
//             ("".to_string(), "".to_string()),
//             ("Test User".to_string(), "test@example.com".to_string()),
//             mock_callback,
//             mock_callback,
//             Some(vec!["manual_sync.txt".to_string()]),
//             "Manual sync of specific file".to_string(),
//             mock_log,
//         ));
        
//         assert!(result.is_ok());
//         assert_eq!(result.unwrap(), Some(true));
        
//         // Pull in clone to verify changes were pushed
//         Command::new("git")
//             .args(&["pull"])
//             .current_dir(&clone_path)
//             .output()
//             .expect("Failed to pull changes");
        
//         // Verify file exists in clone
//         assert!(clone_path.join("manual_sync.txt").exists());
//         let content = fs::read_to_string(clone_path.join("manual_sync.txt")).unwrap();
//         assert_eq!(content, "Manual sync content");
//     }
    
//     #[test]
//     fn test_get_uncommitted_file_paths() {
//         let (local_path, _clone_path, _temp_dir) = setup_test_repos();
        
//         // Create a new file
//         fs::write(local_path.join("uncommitted.txt"), "Uncommitted content").unwrap();
        
//         // Modify existing file
//         fs::write(local_path.join("initial.txt"), "Modified content").unwrap();
        
//         // Delete file and create folder
//         fs::remove_file(local_path.join("initial.txt")).unwrap();
//         fs::create_dir_all(local_path.join("new_folder")).unwrap();
//         fs::write(local_path.join("new_folder/nested_file.txt"), "Nested content").unwrap();
        
//         // Get uncommitted changes
//         let uncommitted = block_on(get_uncommitted_file_paths(
//             local_path.to_str().unwrap(),
//             mock_log,
//         ));
        
//         // Check for expected paths
//         assert!(uncommitted.iter().any(|(path, _)| path == "uncommitted.txt"));
//         assert!(uncommitted.iter().any(|(path, _)| path == "initial.txt"));
//         assert!(uncommitted.iter().any(|(path, _)| path == "new_folder/nested_file.txt"));
        
//         // Check for expected status codes
//         let new_file = uncommitted.iter().find(|(path, _)| path == "uncommitted.txt");
//         assert!(new_file.is_some());
//         assert_eq!(new_file.unwrap().1, 3);  // Addition
        
//         let deleted_file = uncommitted.iter().find(|(path, _)| path == "initial.txt");
//         assert!(deleted_file.is_some());
//         assert_eq!(deleted_file.unwrap().1, 2);  // Deletion
//     }
    
//     #[test]
//     fn test_get_branch_name() {
//         let (local_path, _clone_path, _temp_dir) = setup_test_repos();
        
//         // Get branch name
//         let branch = block_on(get_branch_name(
//             &local_path.to_str().unwrap().to_string(),
//             mock_log,
//         ));
        
//         // Should be "main" or "master" depending on git version
//         assert!(branch.is_some());
//         assert!(branch.unwrap() == "main" || branch.unwrap() == "master");
//     }
    
//     #[test]
//     fn test_clone_repository() {
//         let (_local_path, _clone_path, temp_dir) = setup_test_repos();
        
//         // Create path for a new clone
//         let new_clone_path = temp_dir.path().join("new_clone");
        
//         // Clone the repository
//         let result = block_on(clone_repository(
//             format!("{}", temp_dir.path().join("origin").to_str().unwrap()),
//             new_clone_path.to_str().unwrap().to_string(),
//             "HTTPS".to_string(),
//             ("".to_string(), "".to_string()),
//             ("Test User".to_string(), "test@example.com".to_string()),
//             |_| async { () },
//             |_| async { () },
//             mock_log,
//         ));
        
//         assert!(result.is_ok());
        
//         // Verify clone was successful by checking for initial file
//         assert!(new_clone_path.join("initial.txt").exists());
//     }
// }

//////////////////////////////////////////////////////////////////////////////
// Planner sync regressions
//
// Check that a phone page edit can follow remote integration without staging
// unrelated planner paths, and that a same-page conflict leaves the draft.
//////////////////////////////////////////////////////////////////////////////

#[cfg(test)]
mod planner_sync_regressions {
    use crate::api::git_manager::{download_changes, upload_changes, LogType};
    use flutter_rust_bridge::DartFnFuture;
    use git2::{IndexAddOption, Repository, Signature};
    use std::fs;
    use std::path::{Path, PathBuf};

    struct TestDirectory(PathBuf);

    impl TestDirectory {
        fn new() -> Self {
            let path =
                std::env::temp_dir().join(format!("gitsync-planner-sync-{}", uuid::Uuid::new_v4()));
            fs::create_dir_all(&path).unwrap();
            Self(path)
        }
    }

    impl Drop for TestDirectory {
        fn drop(&mut self) {
            let _ = fs::remove_dir_all(&self.0);
        }
    }

    fn no_op() -> DartFnFuture<()> {
        Box::pin(async {})
    }

    fn no_op_log(_kind: LogType, _message: String) -> DartFnFuture<()> {
        no_op()
    }

    fn write(repo: &Repository, path: &str, contents: &str) {
        let full_path = repo.workdir().unwrap().join(path);
        fs::create_dir_all(full_path.parent().unwrap()).unwrap();
        fs::write(full_path, contents).unwrap();
    }

    fn commit_worktree(repo: &Repository, message: &str) {
        let mut index = repo.index().unwrap();
        index.add_all(["."], IndexAddOption::DEFAULT, None).unwrap();
        index.write().unwrap();
        let tree_id = index.write_tree().unwrap();
        let tree = repo.find_tree(tree_id).unwrap();
        let signature = Signature::now("Planner sync test", "planner-sync@example.test").unwrap();
        let parents = repo
            .head()
            .ok()
            .and_then(|head| head.peel_to_commit().ok())
            .into_iter()
            .collect::<Vec<_>>();
        let parent_refs = parents.iter().collect::<Vec<_>>();
        repo.commit(
            Some("HEAD"),
            &signature,
            &signature,
            message,
            &tree,
            &parent_refs,
        )
        .unwrap();
    }

    fn push_head(repo: &Repository) {
        let branch = repo.head().unwrap().shorthand().unwrap().to_string();
        let refspec = format!("refs/heads/{branch}");
        repo.find_remote("origin")
            .unwrap()
            .push(&[refspec.as_str()], None)
            .unwrap();
    }

    fn setup_repositories(root: &Path) -> (PathBuf, PathBuf, PathBuf) {
        let origin_path = root.join("origin.git");
        Repository::init_bare(&origin_path).unwrap();

        let seed_path = root.join("seed");
        let seed = Repository::init(&seed_path).unwrap();
        seed.config()
            .unwrap()
            .set_str("user.name", "Planner sync test")
            .unwrap();
        seed.config()
            .unwrap()
            .set_str("user.email", "planner-sync@example.test")
            .unwrap();
        seed.remote("origin", origin_path.to_str().unwrap())
            .unwrap();
        seed.config()
            .unwrap()
            .set_str("remote.origin.fetch", "+refs/heads/*:refs/remotes/origin/*")
            .unwrap();

        write(&seed, "Planner/2027/YearOf2027.ap", "old plan\n");
        write(
            &seed,
            "Planner/.agents/skills/planner/references/planner_format.md",
            "old wording\n",
        );
        write(&seed, "Planner/2026/Day.ap", "[] task\n");
        commit_worktree(&seed, "Initial planner files");
        push_head(&seed);

        let phone_path = root.join("phone");
        Repository::clone(origin_path.to_str().unwrap(), &phone_path).unwrap();
        let remote_editor_path = root.join("remote-editor");
        Repository::clone(origin_path.to_str().unwrap(), &remote_editor_path).unwrap();
        (origin_path, phone_path, remote_editor_path)
    }

    fn read(repo_path: &Path, path: &str) -> String {
        fs::read_to_string(repo_path.join(path)).unwrap()
    }

    fn read_head_file(repo: &Repository, path: &str) -> String {
        let commit = repo.head().unwrap().peel_to_commit().unwrap();
        let tree = commit.tree().unwrap();
        let entry = tree.get_path(Path::new(path)).unwrap();
        let blob = repo.find_blob(entry.id()).unwrap();
        String::from_utf8(blob.content().to_vec()).unwrap()
    }

    #[test]
    fn planner_edit_integrates_remote_files_and_only_commits_the_phone_page() {
        let runtime = tokio::runtime::Builder::new_multi_thread()
            .enable_all()
            .build()
            .unwrap();
        let temporary = TestDirectory::new();
        let (origin_path, phone_path, remote_editor_path) = setup_repositories(&temporary.0);
        let phone = Repository::open(&phone_path).unwrap();
        let remote_editor = Repository::open(&remote_editor_path).unwrap();

        write(
            &remote_editor,
            "Planner/2027/YearOf2027.ap",
            "new remote plan\n",
        );
        write(
            &remote_editor,
            "Planner/.agents/skills/planner/references/planner_format.md",
            "new remote wording\n",
        );
        commit_worktree(&remote_editor, "Remote planner updates");
        push_head(&remote_editor);
        let origin = Repository::open_bare(&origin_path).unwrap();
        assert_eq!(read_head_file(&origin, "Planner/2027/YearOf2027.ap"), "new remote plan\n");

        let phone_page = "Planner/2026/Day.ap".to_string();
        write(&phone, &phone_page, "[X] task\n");
        let remote = "origin".to_string();
        let provider = "HTTPS".to_string();
        let credentials = (String::new(), String::new());
        let author = (
            "Planner sync test".to_string(),
            "planner-sync@example.test".to_string(),
        );

        let pulled = runtime
            .block_on(download_changes(
                &phone_path.to_string_lossy().to_string(),
                &remote,
                &provider,
                &credentials,
                None,
                &author,
                no_op,
                no_op_log,
            ))
            .unwrap();
        assert_eq!(pulled, Some(true));
        assert_eq!(
            read(&phone_path, "Planner/2027/YearOf2027.ap"),
            "new remote plan\n"
        );
        assert_eq!(
            read(
                &phone_path,
                "Planner/.agents/skills/planner/references/planner_format.md"
            ),
            "new remote wording\n"
        );
        assert_eq!(read(&phone_path, &phone_page), "[X] task\n");

        // Recreate a stale phone snapshot after its Git branch already has
        // the remote files, which was the state that caused broad staging.
        write(&phone, "Planner/2027/YearOf2027.ap", "old plan\n");
        write(
            &phone,
            "Planner/.agents/skills/planner/references/planner_format.md",
            "old wording\n",
        );

        let pushed = runtime
            .block_on(upload_changes(
                &phone_path.to_string_lossy().to_string(),
                &remote,
                &provider,
                &credentials,
                None,
                &author,
                Some(vec![phone_page.clone()]),
                &"Phone planner edit".to_string(),
                no_op,
                no_op,
                no_op_log,
            ))
            .unwrap();

        assert_eq!(pushed, Some(true));
        let origin = Repository::open_bare(&origin_path).unwrap();
        assert_eq!(
            read_head_file(&origin, "Planner/2027/YearOf2027.ap"),
            "new remote plan\n"
        );
        assert_eq!(
            read_head_file(
                &origin,
                "Planner/.agents/skills/planner/references/planner_format.md"
            ),
            "new remote wording\n"
        );
        assert_eq!(read_head_file(&origin, &phone_page), "[X] task\n");
    }

    #[test]
    fn planner_conflict_keeps_the_phone_draft_and_does_not_advance_its_branch() {
        let runtime = tokio::runtime::Builder::new_multi_thread()
            .enable_all()
            .build()
            .unwrap();
        let temporary = TestDirectory::new();
        let (_origin_path, phone_path, remote_editor_path) = setup_repositories(&temporary.0);
        let phone = Repository::open(&phone_path).unwrap();
        let remote_editor = Repository::open(&remote_editor_path).unwrap();
        let phone_page = "Planner/2026/Day.ap";
        let old_head = phone.head().unwrap().target().unwrap();

        write(&remote_editor, phone_page, "[X] remote task\n");
        commit_worktree(&remote_editor, "Remote changed the same planner page");
        push_head(&remote_editor);
        write(&phone, phone_page, "[X] phone task\n");

        let result = runtime.block_on(download_changes(
            &phone_path.to_string_lossy().to_string(),
            &"origin".to_string(),
            &"HTTPS".to_string(),
            &(String::new(), String::new()),
            None,
            &(
                "Planner sync test".to_string(),
                "planner-sync@example.test".to_string(),
            ),
            no_op,
            no_op_log,
        ));
        assert!(result.is_err());
        assert_eq!(read(&phone_path, phone_page), "[X] phone task\n");
        assert_eq!(phone.head().unwrap().target().unwrap(), old_head);
    }
}
