# RadMan
RadMan (**Rad**ius **Man**ager) is a FreeRadius Manager - an easy to use FreeRadius Management GUI.  
Brought to you free and open-source by NetCore j.s.a., the company behind [Unimus](https://unimus.net/).

![](https://github.com/netcore-jsa/radman/raw/master/RadMan-small.png)

If you want to see more of RadMan, check the [Screenshots](https://github.com/netcore-jsa/radman/tree/master/screenshots).

# Table of Contents
- [What is RadMan](#what-is-radman)
- [Screenshots](#screenshots)
- [How does RadMan work](#how-does-radman-work)
- [How to deploy RadMan](#how-to-deploy-radman)
- [How to upgrade RadMan](#how-to-upgrade-radman)
- [RadMan config file](#radman-config-file)
- [Common startup issues](#common-startup-issues)

# What is RadMan
Simply, RadMan is a FreeRadius Management GUI.  
We wrote RadMan because we were not happy with existing FreeRadius management options.

RadMan does **not** manage FreeRadius itself (it does not touch the FreeRadius config files).  
What RadMan offers is an easy way to manage a FreeRadius DB in a web interface.

RadMan aims to be simple to use, super fast to deploy and easy to maintain.

RadMan has a light and a dark theme. By default, it follows the theme of your operating system, and you can change this with the `Theme` selector in the menu.

# Screenshots
Please check: https://github.com/netcore-jsa/radman/tree/master/screenshots

# How does RadMan work
RadMan works by inserting / updating / removing records from the FreeRadius database tables.  
RadMan also requires a database itself, for storing its own data.

RadMan therefore initiates 2 DB connections:
- to the Radius database
- to its own database

### Radius DB
For the Radius DB, RadMan manipulates all required tables to manage a Radius database:  
`nas`, `radacct`, `radcheck`, `radgroupcheck`, `radgroupreply`, `radhuntgroup`, `radreply`, `radusergroup`

Just by deploying RadMan and pointing it at a working FreeRadius database, you will be able to see a list of NASes (`nas` table), NAS groups (`radhuntgroup` table), user/group mappings (`radusergroup` table) and the accounting table (`radacct`).

To see records from `radcheck`, `radgroupcheck` and `radreply` and `radgroupreply`, you will have to tell RadMan which Radius Attributes you want it to manage.  
If you want RadMan to simply manage everything you already have in your Radius deploy, click `Load from Radius` for both `Authentication attributes` and `Authorization attributes` in the `Attributes` menu.

After this, you can check the `Auth (AA)` menu in the `Radius` section, and you should see full Attribute mappings for your users and groups (as mentioned, these come from `radcheck`, `radgroupcheck`, `radreply` and `radgroupreply` tables).

To manage Users and Groups, you will want to tell RadMan which Users and Groups it should manage.  
As previously, to simply manage everything you already have in your Radius deploy, click `Load from Radius` in the `Users` and `User groups` menus.

You will now be able to fully manage Radius users and groups in RadMan.  
This enables full attribute assignments for Authentication (`radcheck` and `radgroupcheck` tables) and Authorization (`radreply` and `radgroupreply` tables) under the `Auth (AA)` menu.  
You can now also manage group memberships for users in the `User/Group` menu.

### Adding new objects
The quickest way to add something new is the `Add` button on the left of the menu.  
It opens a wizard, which creates a new NAS, NAS group, user, user group or attribute step by step. The wizard can also set up group memberships and attribute values, so you don't have to go through multiple menus.

### RadMan DB
By using the various menus from the `Radius` category, you can manage the Radius DB.  
In the `RadMan` menu category, you are in turn managing the `RadMan` database.

The RadMan database has 3 purposes:

It tells RadMan which of your Radius Users/Groups/Attributes it should manage.  
(see [Radius DB](#radius-db) section for more details)

It acts as a repository for all Users/Groups/Attributes you can use/configure in RadMan.  
Even if these Users/Groups/Attributes are not present in the Radius DB directly, you can still add them into the Radius DB from RadMan (if we didn't store them in a DB somewhere, they would completely disappear from RadMan if removed from the Radius DB).

It allows you to delete entities globally from the Radius DB.  
For example, when deleting a `User` in `Users` menu in RadMan, you have the option `Remove from Radius`. This would remove this user from all appropriate tables in the Radius DB - `radcheck`, `radreply` and `radusergroup`.  
No more having to crawl through tables manually, or forgetting to clean something up!

As another example, when deleting an `Attribute` in the `Attributes` menu in RadMan, and checking `Remove from Radius`, that attribute will automatically be removed from all records in the `radcheck`, `radgroupcheck`, `radreply` and `radgroupreply` tables. This makes it super-easy and super-fast to remove no-longer used attributes without having to crawl through all the tables yourself.

Please note that User / Group deletions will **not** delete records from the Accounting (`radacct`) table.

# How to deploy RadMan
Before you deploy RadMan, you will need a Java Runtime Environment.  
RadMan works on Java 8, 11, 17, 21 and 25 (Java 17 and newer require RadMan 1.1.0 or newer).  
You can install `openjdk-8-jre`, `openjdk-11-jre`, `openjdk-17-jre`, `openjdk-21-jre` or `openjdk-25-jre` - whichever is available for your Linux distribution.  
Use `apt-get install ...` or `yum install ...` or whatever is appropriate for your environment.

Please keep Java up to date, as updates regularly fix security issues.  
If you use Java 17, 21 or 25, make sure you have at least version `17.0.21.1`, `21.0.13.1` or `25.0.5.1`. Older versions are affected by the Java4Shell vulnerability (CVE-2026-114938).

Before you proceed further, please make sure that `java -version` works, and returns the expected Java version.

Now download a release binary from our [GitHub Releases](https://github.com/netcore-jsa/radman/releases).  
After that, run:
```
mkdir /opt/radman
mkdir /etc/radman

unzip radman*.zip

mv RadMan.jar /opt/radman/RadMan.jar
mv -i radman.properties.example /etc/radman/radman.properties
mv -i radman.default /etc/default/radman
mv -i radman.service /etc/systemd/system/radman.service

systemctl daemon-reload
```

After this, you will want to adjust the configuration file.  
Check the [How does RadMan work](#how-does-radman-work) and [RadMan config file](#radman-config-file) sections for more info.  
(use your favorite editor like `nano` instead of `vim` if you wish)
```
vim /etc/radman/radman.properties
```

After the config file is properly setup, start RadMan:
```
systemctl enable radman
systemctl start radman
```

You can check the log file to see if everything is running:
```
tail -f /var/log/radman
```

You should now see RadMan running at `http://your-server-ip:8089`.  
You may need to adjust `iptables` or other firewalls to allow connections to `8089` on your server.

When connecting to RadMan for the first time, there will be no users in its user database.  
Check the log file for one-time login credentials so you can perform the first login (`tail -f /var/log/radman`).  
After the first login, generate your RadMan users in the `System users` menu.

# How to upgrade RadMan
Download a new release binary from our [GitHub Releases](https://github.com/netcore-jsa/radman/releases).  
You will want to extract `RadMan.jar` from the release package.

Now, just replace `/opt/radman/RadMan.jar` with the newer version and restart the service.  
Example:
```
systemctl stop radman
mv RadMan-new.jar /opt/radman/RadMan.jar
systemctl start radman
```

Please make sure to read the Changelog, as some releases might have more specific migration instructions included.

# RadMan config file
The RadMan config file (`radman.properties`) should be fairly straight-forward to understand.
We ship an example file in the `config-files` directory, which you can adjust for actual RadMan deployments.

From the example file, you will want to adjust 4 values enclosed in `[...]` (square-brackets) for both the `radius database` and the `internal database` sections.

The `radius database` section should point to a fully configured Radius database.  
The `internal database` section should point to a database that RadMan itself will use.  
(this should be empty - RadMan will initialize it automatically on its first run)

RadMan also allows user auth into RadMan itself using LDAP.  
You should configure the appropriate settings in the `ldap` section if you wish to use this.

Having an LDAP account is not enough to log into RadMan. Each LDAP user also has to be created in the `System users` menu, with the same username and `LDAP` as the `Authentication provider`. This is also where you choose if the user is an `ADMIN` or `READ_ONLY`.

# Common startup issues
Most RadMan startup issues will occur because of FreeRadius database incompatibilities.  
RadMan expects the FreeRadius DB schema to conform to the latest official FreeRadius v3 schema.

Here is the schema that RadMan expects to find in the FreeRadius DB:  
https://github.com/FreeRADIUS/freeradius-server/blob/v3.0.x/raddb/mods-config/sql/main/mysql/schema.sql

RadMan also expects to find a `radhuntgroup` table, as described here:  
https://wiki.freeradius.org/guide/SQL-Huntgroup-HOWTO#using-unlang-to-emulate-huntgroup-behaviour-in-sql_building-the-table

RadMan can fail to start with errors such as:
```
SchemaManagementException: Schema-validation: missing column [xxx] in table [xxx]
```
This simply means you need to fix your FreeRadius DB schema as per the latest official FreeRadius v3 schema linked above.  
You should just be able to add the missing columns to existing tables, and RadMan should start working.
