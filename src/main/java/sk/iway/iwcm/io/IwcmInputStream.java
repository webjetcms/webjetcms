package sk.iway.iwcm.io;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Objects;

import sk.iway.iwcm.DBPool;
import sk.iway.iwcm.Tools;

/**
 * Reads CMS files from local, database, packaged JAR or S3 storage.
 * S3 streams use the namespace captured by their {@link IwcmFile}.
 *
 * @Title webjet4
 * @Company Interway s.r.o. (www.interway.sk)
 * @Copyright Interway s.r.o. (c) 2001-2008
 * @author $Author: jeeff $
 * @version $Revision: 1.6 $
 * @created Date: 24.6.2008 12:46:59
 * @modified $Date: 2009/05/11 10:10:50 $
 */
public class IwcmInputStream extends InputStream
{
	private File file;
	private boolean s3;
	private boolean isDBStorage = false;
	private boolean isJarPackaging = false;
	private FileInputStream in = null;
	private InputStream is = null;
	private ByteArrayInputStream databaseBlock;
	private int nextBlockIndex;
	private ArrayList<Integer> nodeIds;
	private int fatId=-1;

	public IwcmInputStream(File f) throws FileNotFoundException {
		this(new IwcmFile(f));
	}

	/**
	 * Opens the file using its selected storage backend.
	 *
	 * @param f source file with its captured storage context
	 * @throws FileNotFoundException if a local file cannot be opened or S3 reports a missing object
	 * @throws UncheckedIOException if opening the S3 object fails for another reason
	 */
	public IwcmInputStream(IwcmFile f) throws FileNotFoundException {
		file = new File(f.getPath());
		String virtualPath = f.getVirtualPath();
		s3 = f.isS3();
		isDBStorage = !s3 && IwcmFsDB.useDBStorage(virtualPath);
		isJarPackaging = !s3 && JarPackaging.isJarPackaging(virtualPath);
		if (s3) {
			try {
				is = f.s3Storage().open(f.s3Key());
			} catch (FileNotFoundException ex) {
				throw ex;
			} catch (IOException ex) {
				throw new UncheckedIOException(ex);
			}
		} else if (isJarPackaging) is = JarPackaging.getInputStream(virtualPath);
		else if (!isDBStorage) in = new FileInputStream(file);
	}

	/**
	 * Opens an independent stream positioned at the requested offset.
	 * S3 limits the response to the requested length; other backends only skip the offset,
	 * so callers must limit their reads to {@code length} bytes themselves.
	 *
	 * @param f source file
	 * @param offset nonnegative zero-based byte offset
	 * @param length requested range length in bytes; applied by S3 only
	 * @throws IOException if opening the stream or skipping to the offset fails
	 */
	public IwcmInputStream(IwcmFile f, long offset, long length) throws IOException {
		if (f.isS3()) {
			s3 = true;
			is = f.s3Storage().open(f.s3Key(), offset, length);
		} else {
			isJarPackaging = true;
			is = new IwcmInputStream(f);
			try { is.skipNBytes(offset); }
			catch (IOException ex) { is.close(); throw ex; }
		}
	}

	public IwcmInputStream(File f, int fatId) {
		this(IwcmFsDB.getVirtualPath(f.getPath()), fatId);
	}

	/**
	 * Selects a database version by its ID, or opens the currently configured storage when no ID is supplied.
	 * A positive ID keeps database history accessible even when the path now routes to S3.
	 *
	 * @param virtualPath absolute CMS path
	 * @param fatId positive database file ID, or a nonpositive value to select the current file
	 * @throws UncheckedIOException if opening the current file fails
	 */
	public IwcmInputStream(String virtualPath, int fatId) {
		this.fatId = fatId;
		file = new File(Tools.getRealPath(virtualPath));
		isDBStorage = fatId > 0 || IwcmFsDB.useDBStorage(virtualPath);
		if (fatId <= 0) {
			try {
				is = new IwcmInputStream(new IwcmFile(file));
				isDBStorage = false;
				isJarPackaging = true;
			} catch (FileNotFoundException ex) { throw new UncheckedIOException(ex); }
		}
	}

	public IwcmInputStream(String filename) throws FileNotFoundException {
		this(filename, false);
	}

	public IwcmInputStream(String path, boolean isVirtualPath) throws FileNotFoundException {
		this(new IwcmFile(isVirtualPath ? Tools.getRealPath(path) : path));
	}

	@Override
	public int read() throws IOException
	{
		if (isDBStorage)
		{
			if (!loadFile())
			{
				return -1;
			}
			return databaseBlock.read();
		}
		else if (isJarPackaging || s3)
		{
			return is.read();
		}
		else
		{
			return in.read();
		}
	}

	@Override
	public int read(byte[] result) throws IOException
	{
		if (isDBStorage)
		{
			return read(result, 0, result.length);
		}
		else if (isJarPackaging || s3)
		{
			return is.read(result);
		}
		else
		{
			return in.read(result);
		}
	}

	@Override
	public int read(byte[] b, int off, int len) throws IOException
	{
		if (isDBStorage)
		{
			Objects.checkFromIndexSize(off, len, b.length);
			if (len == 0) return 0;
			if (!loadFile())
			{
				return -1;
			}
			return databaseBlock.read(b, off, len);
		}
		else if (isJarPackaging || s3)
		{
			return is.read(b, off, len);
		}
		else
		{
			return in.read(b, off, len);
		}
	}

	@Override// close je potrebne zavolat,inak zostavaju otvorene spojenia do databazy.
	public void close() throws IOException
	{
		if (isDBStorage)
		{
			try
			{
				if (databaseBlock != null) databaseBlock.close();
			}
			catch (Exception e)
			{
				sk.iway.iwcm.Logger.error(e);
			}
		}
		else if (isJarPackaging || s3)
		{
			is.close();
		}
		else
		{
			in.close();
		}
	}

	private boolean loadFile() throws IOException
	{
		return loadFile(true);
	}

	private boolean loadFile(boolean allowRefresh) throws IOException
	{
		if (databaseBlock != null && databaseBlock.available() > 0) return true;
		if (nodeIds != null && nextBlockIndex == nodeIds.size()) return false;

		String virtualPath = IwcmFsDB.getVirtualPath(file.getPath());
		Integer currentId = IwcmFsDB.getFatIdTable().get(virtualPath);
		if (currentId == null) throw new FileNotFoundException(virtualPath);
		try (Connection connection = DBPool.getConnection())
		{
			if (connection == null) throw new IOException("Cannot connect to database to read " + virtualPath);
			if (nodeIds == null)
			{
				ArrayList<Integer> ids = new ArrayList<>();
				try (PreparedStatement query = connection.prepareStatement("select node_id from file_data where file_fat_id = ? order by node_id asc"))
				{
					query.setInt(1, fatId > 0 ? fatId : currentId);
					try (ResultSet rows = query.executeQuery())
					{
						while (rows.next()) ids.add(rows.getInt("node_id"));
					}
				}
				if (!ids.isEmpty() || existsInDb(currentId)) nodeIds = ids;
			}
			if (nodeIds != null)
			{
				while (nextBlockIndex < nodeIds.size())
				{
					databaseBlock = readBlock(connection, nodeIds.get(nextBlockIndex));
					nextBlockIndex++;
					if (databaseBlock.available() > 0) return true;
				}
				return false;
			}
		}
		catch (SQLException ex)
		{
			throw new IOException("Cannot read database file " + virtualPath, ex);
		}

		// An empty block list for an unknown file can come from a stale file ID.
		if (!allowRefresh) throw new FileNotFoundException(virtualPath);
		IwcmFsDB.loadHashTables(true);
		return loadFile(false);
	}

	private ByteArrayInputStream readBlock(Connection connection, int nodeId) throws SQLException, IOException
	{
		try (PreparedStatement query = connection.prepareStatement("select data from file_data where node_id = ? "))
		{
			query.setInt(1, nodeId);
			try (ResultSet row = query.executeQuery())
			{
				if (!row.next()) throw new IOException("Missing database block " + nodeId + " for " + file);
				try (InputStream data = row.getBinaryStream("data"))
				{
					if (data == null) throw new IOException("Missing data in database block " + nodeId + " for " + file);
					return new ByteArrayInputStream(data.readAllBytes());
				}
			}
		}
	}

	public boolean existsInDb(int fatId)
	{
		Connection db_conn = null;
		PreparedStatement ps = null;
		ResultSet rs = null;
		try
		{
			db_conn = DBPool.getConnection();
			ps = db_conn.prepareStatement("select file_fat_id from file_fat where file_fat_id = ?");
			ps.setInt(1, fatId);
			rs = ps.executeQuery();
			while (rs.next())
			{
				return true;
			}
			rs.close();
			ps.close();
			db_conn.close();
			rs = null;
			ps = null;
			db_conn = null;
		}
		catch (Exception ex)
		{
			sk.iway.iwcm.Logger.error(ex);
		}
		finally
		{
			try
			{
				if (rs != null)
					rs.close();
				if (ps != null)
					ps.close();
				if (db_conn != null)
					db_conn.close();
			}
			catch (Exception ex2)
			{
			}
		}
		return false;
	}
}
